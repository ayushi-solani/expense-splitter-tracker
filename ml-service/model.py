import math
import re

import numpy as np
from sklearn.linear_model import LinearRegression

MIN_MONTHS_FOR_TREND = 3
MIN_MONTHS_FOR_RANGE = 4
MONTH_PATTERN = re.compile(r"^\d{4}-(0[1-9]|1[0-2])$")


class ForecastInputError(ValueError):
    """The request data is not usable (bad month label, negative amount, ...)."""


def month_index(label):
    """'2026-11' -> a whole number that goes up by 1 each month."""
    year, month = label.split("-")
    return int(year) * 12 + int(month) - 1


def parse_history(history):
    """Validates the history and returns [(month_index, amount), ...] sorted oldest first."""
    if not isinstance(history, list):
        raise ForecastInputError("history must be a list")

    points = {}
    for item in history:
        if not isinstance(item, dict):
            raise ForecastInputError("each history entry must be an object with month and amount")

        month = item.get("month")
        amount = item.get("amount")

        if not isinstance(month, str) or not MONTH_PATTERN.match(month):
            raise ForecastInputError(f"Invalid month: {month!r} (expected yyyy-MM)")
        if (
            isinstance(amount, bool)
            or not isinstance(amount, (int, float))
            or not math.isfinite(amount)
            or amount < 0
        ):
            raise ForecastInputError(f"Invalid amount for {month}: {amount!r}")

        idx = month_index(month)
        if idx in points:
            raise ForecastInputError(f"Duplicate month: {month}")
        points[idx] = float(amount)

    return sorted(points.items())


def _result(predicted, method, months_used, note, low=None, high=None, trend=None):
    return {
        "predictedAmount": round(predicted, 2),
        "method": method,
        "monthsUsed": months_used,
        "rangeLow": None if low is None else round(low, 2),
        "rangeHigh": None if high is None else round(high, 2),
        "trendPerMonth": None if trend is None else round(trend, 2),
        "confidenceNote": note,
    }


def forecast(history, target_month):
    """
    history:      [{"month": "2026-09", "amount": 4200.0}, ...] complete months only
    target_month: "2026-12", the month to predict (must be after the last month in history)
    """
    if not isinstance(target_month, str) or not MONTH_PATTERN.match(target_month):
        raise ForecastInputError(f"Invalid targetMonth: {target_month!r} (expected yyyy-MM)")

    points = parse_history(history)
    target_idx = month_index(target_month)
    n = len(points)

    if n and target_idx <= points[-1][0]:
        raise ForecastInputError("targetMonth must be after the last month in history")

    # Cold start 1: nothing to learn from
    if n == 0:
        return _result(0.0, "none", 0,
                       "No spending history yet, so there is nothing to forecast from.")

    amounts = np.array([amount for _, amount in points])

    # Cold start 2: too little data for a trend line. A plain average is more honest.
    if n < MIN_MONTHS_FOR_TREND:
        return _result(
            float(amounts.mean()), "average", n,
            f"Only {n} month(s) of history, so this is a simple average. "
            f"A trend forecast needs at least {MIN_MONTHS_FOR_TREND} months.",
        )

    # Trend: fit a straight line through monthly totals and extend it to the target month
    first_idx = points[0][0]
    x = np.array([[idx - first_idx] for idx, _ in points], dtype=float)
    model = LinearRegression().fit(x, amounts)

    predicted = max(float(model.predict([[target_idx - first_idx]])[0]), 0.0)  # spend can't be negative
    slope = float(model.coef_[0])

    low = high = None
    note = (f"Straight-line trend over {n} months. It ignores seasonality "
            f"(festivals, travel, rent changes), so treat it as a rough guide.")
    if n >= MIN_MONTHS_FOR_RANGE:
        residuals = amounts - model.predict(x)
        sigma = math.sqrt(float(np.sum(residuals ** 2)) / (n - 2))  # typical miss of the fitted line
        low = max(predicted - sigma, 0.0)
        high = predicted + sigma
        note += " The range is how far past months typically landed from the trend line."

    return _result(predicted, "linear-regression", n, note, low, high, slope)