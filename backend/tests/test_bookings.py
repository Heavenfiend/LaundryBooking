from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta

from app.booking_policy import week_start
from app.config import now_local
from app.db import SessionLocal
from app.models import Booking, Laundry
from sqlalchemy import select
from helpers import book, bookings, day, register, slot


def test_schedule_window_is_fourteen_days_back_and_seven_days_forward(owner, code):
    body = owner.get(f"/laundries/{code}/bookings").json()
    assert body["date_from"] == day(-14).isoformat()
    assert body["date_to"] == day(7).isoformat()
    assert body["bookings"] == []
    assert body["weekly_remaining_minutes"][week_start(now_local()).date().isoformat()] == 240


def test_member_books_a_slot(owner, code, member):
    created = book(member, code, day(1), 10)
    assert created["name"] == "Боря"
    assert created["mine"] is True
    assert created["start"] == f"{day(1)}T10:00:00"
    assert created["end"] == f"{day(1)}T11:00:00"

    seen_by_owner = bookings(owner, code)
    assert len(seen_by_owner) == 1
    assert seen_by_owner[0]["mine"] is False


def test_taken_slot_cannot_be_booked_again(owner, code, member):
    book(owner, code, day(1), 10)
    assert member.post(f"/laundries/{code}/bookings", json=slot(day(1), 10)).status_code == 409
    assert owner.post(f"/laundries/{code}/bookings", json=slot(day(1), 10)).status_code == 409


def test_overlapping_interval_is_rejected(owner, code, member):
    book(owner, code, day(1), 10)
    start = datetime.fromisoformat(f"{day(1)}T10:30:00")
    response = member.post(
        f"/laundries/{code}/bookings",
        json={"start": start.isoformat(), "end": (start + timedelta(minutes=30)).isoformat()},
    )
    assert response.status_code == 409


def test_adjacent_slots_do_not_conflict(owner, code, member):
    book(owner, code, day(1), 10)
    book(member, code, day(1), 11)
    book(member, code, day(1), 9)
    assert len(bookings(owner, code)) == 3


def test_last_hour_of_day_ends_at_midnight(owner, code):
    created = book(owner, code, day(1), 23)
    assert created["end"] == f"{day(2)}T00:00:00"


def test_cannot_book_past_time(owner, code):
    now = now_local()
    body = {
        "start": (now - timedelta(hours=2)).isoformat(),
        "end": (now - timedelta(hours=1)).isoformat(),
    }
    assert owner.post(f"/laundries/{code}/bookings", json=body).status_code == 400


def test_booking_opens_exactly_seven_days_before_start(owner, code, monkeypatch):
    now = datetime.combine(day(0), datetime.min.time()).replace(hour=10, minute=0)
    monkeypatch.setattr("app.routers.bookings.now_local", lambda: now)
    assert owner.post(f"/laundries/{code}/bookings", json=slot(day(7), 10)).status_code == 200
    assert owner.post(f"/laundries/{code}/bookings", json=slot(day(7), 11)).status_code == 400
    assert owner.post(f"/laundries/{code}/bookings", json=slot(day(8), 0)).status_code == 400


def test_only_half_hour_grid_and_supported_lengths(owner, code):
    path = f"/laundries/{code}/bookings"
    assert owner.post(path, json=slot(day(1), 10, hours=2)).status_code == 400
    assert owner.post(path, json={"start": f"{day(1)}T09:15", "end": f"{day(1)}T09:45"}).status_code == 400
    first = owner.post(path, json={"start": f"{day(1)}T09:00", "end": f"{day(1)}T09:30"})
    assert first.status_code == 200, first.text
    assert owner.post(path, json={"start": f"{day(1)}T09:30", "end": f"{day(1)}T10:00"}).status_code == 200


def test_weekly_limit_across_laundries_and_cancellation(owner, code):
    second = owner.post("/laundries", json={"name": "Вторая прачечная"}).json()["code"]
    path = f"/laundries/{code}/bookings"
    other_path = f"/laundries/{second}/bookings"
    ids = [book(owner, code, day(1), hour)["id"] for hour in (9, 10, 11)]
    with ThreadPoolExecutor(max_workers=2) as pool:
        first = pool.submit(owner.post, path, json=slot(day(1), 12))
        second = pool.submit(owner.post, other_path, json=slot(day(1), 13))
        responses = [first.result(), second.result()]
    assert sorted(response.status_code for response in responses) == [200, 409]
    denied = next(response for response in responses if response.status_code == 409)
    assert "Лимит исчерпан" in denied.json()["detail"]
    week = week_start(datetime.combine(day(1), datetime.min.time())).date().isoformat()
    assert owner.get(other_path).json()["weekly_remaining_minutes"][week] == 0
    assert owner.delete(f"{path}/{ids[0]}").status_code == 200
    assert owner.get(other_path).json()["weekly_remaining_minutes"][week] == 60


def test_personal_history_returns_only_recent_own_entries(owner, code, member, monkeypatch):
    now = now_local().replace(second=0, microsecond=0)
    monkeypatch.setattr("app.routers.bookings.now_local", lambda: now)
    with SessionLocal() as db:
        laundry_id = db.scalar(select(Laundry.id).where(Laundry.code == code))
        for actor, end in [(owner, now - timedelta(days=14)), (owner, now - timedelta(days=14, minutes=1)), (member, now)]:
            db.add(Booking(
                laundry_id=laundry_id, user_id=actor.id, start_at=end - timedelta(minutes=30), end_at=end,
            ))
        db.commit()
    personal = owner.get(f"/laundries/{code}/bookings").json()["my_bookings"]
    assert len(personal) == 1
    assert personal[0]["mine"] is True
    assert personal[0]["end"] == (now - timedelta(days=14)).isoformat()


def test_end_must_be_after_start(owner, code):
    body = slot(day(1), 10)
    body["end"] = body["start"]
    assert owner.post(f"/laundries/{code}/bookings", json=body).status_code == 400


def test_member_cancels_own_booking(owner, code, member):
    created = book(member, code, day(1), 10)
    assert member.delete(f"/laundries/{code}/bookings/{created['id']}").status_code == 200
    assert bookings(owner, code) == []
    # слот снова свободен
    assert owner.post(f"/laundries/{code}/bookings", json=slot(day(1), 10)).status_code == 200


def test_member_cannot_delete_someone_elses_booking(owner, code, member):
    created = book(owner, code, day(1), 10)
    assert member.delete(f"/laundries/{code}/bookings/{created['id']}").status_code == 403
    assert len(bookings(owner, code)) == 1


def test_admin_deletes_any_booking(owner, code, member):
    created = book(member, code, day(1), 10)
    assert owner.delete(f"/laundries/{code}/bookings/{created['id']}").status_code == 200
    assert bookings(owner, code) == []


def test_booking_of_another_laundry_is_not_found(client, owner, code):
    created = book(owner, code, day(1), 10)
    stranger = register(client)
    other_code = stranger.post(
        "/laundries", json={"name": "Чужая", "description": "", "capacity": 3}
    ).json()["code"]
    assert stranger.delete(f"/laundries/{other_code}/bookings/{created['id']}").status_code == 404
    assert stranger.delete(f"/laundries/{other_code}/bookings/999999999").status_code == 404
    assert len(bookings(owner, code)) == 1


def test_outsiders_have_no_access_to_schedule(client, code):
    outsider = register(client)
    assert outsider.get(f"/laundries/{code}/bookings").status_code == 403
    assert outsider.post(f"/laundries/{code}/bookings", json=slot(day(1), 10)).status_code == 403
    assert outsider.get(f"/laundries/{code}/export").status_code == 403
    assert client.get(f"/api/laundries/{code}/bookings").status_code == 401
