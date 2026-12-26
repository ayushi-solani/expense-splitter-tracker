import os

from flask import Flask, jsonify, request

from model import ForecastInputError, forecast

app = Flask(__name__)


@app.errorhandler(ForecastInputError)
def bad_input(error):
    return jsonify({"error": str(error)}), 400


@app.post("/forecast")
def forecast_route():
    data = request.get_json(silent=True)
    if not isinstance(data, dict):
        raise ForecastInputError("Request body must be a JSON object")
    return jsonify(forecast(data.get("history"), data.get("targetMonth")))


@app.get("/health")
def health():
    return jsonify({"status": "ok"})


if __name__ == "__main__":
    # Local only. Set FLASK_DEBUG=1 yourself if you want the debugger.
    app.run(host="127.0.0.1", port=5000, debug=os.environ.get("FLASK_DEBUG") == "1")