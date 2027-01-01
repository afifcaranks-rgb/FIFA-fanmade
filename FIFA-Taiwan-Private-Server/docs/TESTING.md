# Testing without Termux

The backend tests run automatically on GitHub Actions after a push or pull request
that changes the server code.

To run them manually:
1. Open the repository on GitHub.
2. Open the **Actions** tab.
3. Select **Backend tests**.
4. Select **Run workflow**.

The tests use a temporary SQLite database and bind only to localhost. They do not
connect to EA services and do not require the FIFA APK.

A green workflow confirms only that the independent demo API tests pass. It does
not establish compatibility with FIFA Mobile 15.5.04.
