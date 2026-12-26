import pytest

from model import ForecastInputError, forecast


def months(*amounts, start_year=2026, start_month=1):
    out = []
    year, month = start_year, start_month
    for amount in amounts:
        out.append({"month": f"{year}-{month:02d}", "amount": amount})
        month += 1
        if month == 13:
            year, month = year + 1, 1
    return out


def test_no_history_gives_zero():
    result = forecast([], "2026-06")
    assert result["method"] == "none"
    assert result["predictedAmount"] == 0.0


def test_two_months_falls_back_to_average():
    result = forecast(months(100, 300), "2026-04")
    assert result["method"] == "average"
    assert result["predictedAmount"] == pytest.approx(200.0)


def test_perfect_trend_is_extended_across_a_gap():
    # Jan to Apr: 100, 200, 300, 400. Skipping May, June should be 600.
    result = forecast(months(100, 200, 300, 400), "2026-06")
    assert result["method"] == "linear-regression"
    assert result["predictedAmount"] == pytest.approx(600.0)
    assert result["trendPerMonth"] == pytest.approx(100.0)
    assert result["rangeLow"] == pytest.approx(600.0)  # a perfect line has no error band
    assert result["rangeHigh"] == pytest.approx(600.0)


def test_prediction_is_never_negative():
    result = forecast(months(300, 200, 100), "2026-09")
    assert result["predictedAmount"] == 0.0


def test_rejects_bad_input():
    with pytest.raises(ForecastInputError):
        forecast([{"month": "2026-13", "amount": 10}], "2027-01")
    with pytest.raises(ForecastInputError):
        forecast([{"month": "2026-01", "amount": -5}], "2026-03")
    with pytest.raises(ForecastInputError):
        forecast(months(100, 200), "2026-02")  # target is not after the last month