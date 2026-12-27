# Expense Splitter & Tracker

A full-stack app for splitting expenses with friends and tracking your own spending. Groups can split bills equally or item by item (with tax and tip shared fairly), settle up in the fewest possible payments, and handle several currencies. A personal tracker shows where your money goes, compares months and weeks, and a small ML service forecasts next month's spending.

The backend does the interesting work: an exact minimum-payments algorithm, splits that add up to the cent, and a forecast that is honest about how little data it has.

**Status:** the backend and ML service are complete and tested. The React frontend is in progress.

## Features

**Groups and splitting**
- Create groups, add members, leave or delete a group (leaving needs a zero balance, deleting needs everyone settled up)
- Equal splits, splits between chosen members, or itemized bills where each item is shared by different people and tax/tip is divided in proportion to what each person ordered
- Every share is calculated in whole cents, so the shares always add up exactly to the total
- Only the person who paid can edit or delete an expense

**Settling up**
- Balances per member and a list of suggested payments that is the true minimum (see below)
- Record payments with overpay protection (you cannot pay more than you owe, or more than the other person is owed)
- Group summary as a PDF

**Multi-currency**
- Pay in any currency inside a group. The original amount, the exchange rate and the converted amount are all stored, so old expenses never change when rates move
- Rates come from the free Frankfurter API, or you can send your own rate
- Settlements can also be paid in another currency

**Personal tracker**
- Spending by category, this month so far against the same days last month, this week against the same days last week
- Plain-language insights such as "You spent 28.2% more than the same days last month" or "5.0x your usual weekly amount on Food"
- Monthly trend, per category if you like
- "Your spending" means your personal expenses plus your share of group expenses

**Forecast**
- Predicts next month (or this month) for overall spending or one category, with a range based on how far past months landed from the trend
- Honest about thin data: with fewer than 3 months it returns a plain average and says so

**Accounts**
- Register and log in with JWT, change password, and a forgot/reset password flow with single-use reset tokens

## How the interesting parts work

### Minimum payments (`DebtSimplificationService`)

If a set of people's balances add up to zero, they can settle among themselves with one payment fewer than the number of people. So the fewest payments for a group is:

```
people with a balance  -  maximum number of separate groups whose balances each sum to zero
```

Finding that maximum is NP-hard in general. The service solves it exactly with a bitmask DP over subsets for groups of up to 16 people, and falls back to greedy matching above that. A greedy "biggest creditor pays biggest debtor" approach is not always optimal. For example, with eight people owing or owed:

```
-5, +9, +8, -6, +1, -8, +4, -3
```

greedy needs 6 payments, and the true minimum is 5. This case is in the unit tests.

### Money maths (`SplitCalculator`)

All splitting works in whole cents. Leftover cents go to the people who lost the most to rounding (largest-remainder method), so a 100.00 bill split three ways is 33.34 + 33.33 + 33.33, never 99.99. Currency conversion rescales shares the same way, so converted shares still add up exactly to the converted total.

### Forecast (`ml-service/model.py`)

A straight line fitted to monthly totals with scikit-learn. Choices that keep it honest:
- Only complete months are used (the current month is partial and would drag the forecast down)
- Empty months from before the user started tracking are dropped, so they don't look like growth
- Fewer than 3 months: plain average. 4 or more: a range based on typical past error
- It cannot see seasonality (festivals, travel), and the response says so

## Tech stack

| Part | Technology |
|---|---|
| API | Java 17+ (developed on 21 and 25), Spring Boot 3.3, Spring Security, Spring Data JPA / Hibernate |
| Auth | JWT (jjwt), BCrypt password hashing |
| Database | MySQL 8 |
| Forecast service | Python, Flask, scikit-learn |
| PDF | iText 8 |
| Exchange rates | Frankfurter API (no key needed) |
| Frontend | React + Vite (in progress) |
| Tests | JUnit 5, pytest, a Postman collection |

```
React (Vite)  --->  Spring Boot API  --->  MySQL
                         |
                         +--->  Flask forecast service (scikit-learn)
```

## Run it locally

You need Java 17+, IntelliJ IDEA (it loads the Maven project for you), MySQL 8 and Python 3.10+.

**1. Database**

```sql
CREATE DATABASE expense_tracker;
```

**2. Configuration**

Copy `backend/src/main/resources/application.properties.example` to `application.properties` in the same folder, then set your MySQL password and a long random `app.jwt.secret` (at least 32 characters). This file is git-ignored, so your secrets stay local. Tables are created automatically on first start.

**3. Spring Boot API** (port 8080)

Open the `backend` folder in IntelliJ and let it load the Maven project. Then run `ExpenseTrackerApplication` with the green play button and wait for `Started ExpenseTrackerApplication`. If you have Maven installed, `cd backend && mvn spring-boot:run` does the same.

**4. Forecast service** (port 5000), in a second terminal

```
cd ml-service
python -m venv venv
venv\Scripts\activate          # macOS/Linux: source venv/bin/activate
pip install -r requirements.txt
python app.py
```

Check it with `http://localhost:5000/health`. The API works without it, except the `/api/forecast` endpoints, which return a clear `503`.

**5. Frontend** (in progress)

```
cd frontend
npm install
npm run dev
```

## API overview

All endpoints except `/api/auth/**` need `Authorization: Bearer <token>`.

| Area | Endpoints |
|---|---|
| Auth | `POST /api/auth/register`, `/login`, `/forgot-password`, `/reset-password` |
| Account | `POST /api/account/change-password` |
| Groups | `POST /api/groups`, `GET /api/groups`, `GET /api/groups/{id}`, `POST /api/groups/{id}/members`, `DELETE /api/groups/{id}/members/me` (leave), `DELETE /api/groups/{id}` |
| Expenses | `POST /api/expenses`, `GET /api/expenses`, `GET /api/expenses/{id}`, `PUT /api/expenses/{id}`, `DELETE /api/expenses/{id}`, `GET /api/expenses/group/{groupId}` |
| Balances | `GET /api/groups/{id}/balances`, `GET /api/groups/{id}/settlements/suggested` |
| Settlements | `POST /api/groups/{id}/settlements`, `GET /api/groups/{id}/settlements` |
| Export | `GET /api/groups/{id}/export/pdf` |
| Tracker | `GET /api/tracker/summary`, `GET /api/tracker/trend` |
| Forecast | `GET /api/forecast/overall`, `GET /api/forecast/category/{category}` |

Example, an itemized expense in a group (Pizza is shared by two people, the drink is one person's, 40.00 of tax and tip is shared in proportion):

```json
POST /api/expenses
{
  "groupId": 1,
  "description": "Pizza night",
  "category": "FOOD",
  "expenseDate": "2026-11-03",
  "splitType": "ITEMIZED",
  "items": [
    { "label": "Pizza", "amount": 300.00, "participantEmails": ["a@test.com", "b@test.com"] },
    { "label": "Drink", "amount": 100.00, "participantEmails": ["a@test.com"] }
  ],
  "extraCharges": 40.00
}
```

The shares come out as 275.00 and 165.00.

## Testing

- **Backend:** JUnit tests for the split maths, debt simplification (including the case above), exchange rates, spending analysis, forecast history preparation and JWT handling. Run them in IntelliJ with the Maven panel (Lifecycle, then `test`) or by right-clicking `src/test` and choosing Run.
- **Forecast service:** `cd ml-service && pip install pytest && pytest` (5 tests).
- **End to end:** `docs/postman/expense-tracker-postman-collection.json` is a Postman collection with about 90 requests and 194 assertions. It registers fresh users, builds a group with three members, adds equal and itemized expenses, edits and deletes, converts currencies, settles up, downloads the PDF, checks the tracker and forecast numbers, and tests permissions and error cases. Import it into Postman and use *Run collection* with the Spring Boot API and the forecast service running.

## Project structure

```
backend/      Spring Boot API: controllers, services, entities, JWT security
ml-service/   Flask forecast service and its tests
frontend/     React + Vite client (in progress)
docs/         Postman collection
```

The most useful files to read:
- `backend/.../service/DebtSimplificationService.java`: exact minimum-payments algorithm
- `backend/.../service/SplitCalculator.java`: cent-exact splitting and rescaling
- `backend/.../service/SpendingAnalyzer.java`: tracker totals, comparisons and insights
- `ml-service/model.py`: the forecast and its cold-start handling

## Known limits

- The forecast is a straight line through monthly totals. It cannot see seasonality, so treat it as a rough guide.
- Editing or deleting an expense after payments were recorded can leave someone's balance slightly on the other side of zero. Expenses involving someone who has left a group are locked.
- There is no email service yet. In development the password reset token is printed to the server log, and sending it by email is the one change needed before deploying.
- Personal expenses are stored in the currency you enter and are not converted, so keep them in one currency for the tracker.
- Login tokens cannot be revoked and expire after 24 hours.

