from collections import defaultdict
from datetime import datetime, timedelta

from fastapi import HTTPException
from sqlalchemy import select
from sqlalchemy.orm import Session

from .models import Booking, User

WEEK = timedelta(days=7)
WEEKLY_LIMIT = timedelta(hours=4)
BOOKING_DURATIONS = (timedelta(minutes=30), timedelta(hours=1))


def week_start(value: datetime) -> datetime:
    return (value - timedelta(days=value.weekday())).replace(hour=0, minute=0, second=0, microsecond=0)


def weekly_parts(start: datetime, end: datetime):
    """Разделяет интервал, пересекающий полночь с воскресенья на понедельник."""
    week = week_start(start)
    while week < end:
        yield week, min(end, week + WEEK) - max(start, week)
        week += WEEK


def weekly_usage(db: Session, user_ids: set[int], lo: datetime, hi: datetime):
    usage: dict[tuple[int, datetime], timedelta] = defaultdict(timedelta)
    for user_id, start, end in db.execute(
        select(Booking.user_id, Booking.start_at, Booking.end_at)
        .where(Booking.user_id.in_(user_ids), Booking.start_at < hi, Booking.end_at > lo)
    ):
        for week, duration in weekly_parts(max(lo, start), min(hi, end)):
            usage[user_id, week] += duration
    return usage


def ensure_weekly_limit(
    db: Session,
    changes: list[tuple[int, datetime, datetime, int]],
):
    """Проверяет итоговое изменение лимита в транзакции с записью брони."""
    delta: dict[tuple[int, datetime], timedelta] = defaultdict(timedelta)
    for user_id, start, end, sign in changes:
        for week, duration in weekly_parts(start, end):
            delta[user_id, week] += sign * duration
    increases = {key: value for key, value in delta.items() if value > timedelta()}
    if not increases:
        return
    user_ids = {user_id for user_id, _ in increases}
    weeks = [week for _, week in increases]
    # Блокируем аккаунты в одном порядке. Брони через разные прачечные делят один лимит.
    names = dict(db.execute(
        select(User.id, User.display_name).where(User.id.in_(user_ids)).order_by(User.id).with_for_update()
    ).all())
    usage = weekly_usage(db, user_ids, min(weeks), max(weeks) + WEEK)
    for (user_id, week), increase in increases.items():
        if usage[user_id, week] + increase > WEEKLY_LIMIT:
            raise HTTPException(
                409, f"Лимит исчерпан: {names[user_id]} — максимум 4 часа в неделю с {week:%d.%m.%Y}",
            )
