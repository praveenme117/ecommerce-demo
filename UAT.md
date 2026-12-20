# UAT

CI runs backend tests, builds the API image, checks the frontend JavaScript, runs the authentication and order acceptance flows against disposable PostgreSQL, and smoke-tests the rendered catalogue in headless Chrome. It uses synthetic data and does not touch the deployed database.

These automated checks are not a substitute for human acceptance. They do not cover every browser interaction or the deployed rewrite.

## Manual acceptance

Use an isolated non-production environment and disposable database. Use synthetic accounts and unique test passwords only. The application is a demo: do not use real payment or personal data.

Catalogue: browse, search and open a product; check its name, description and price.

Bag: add a product, change its quantity and remove it; verify the subtotal and empty state.

Account: register, sign in, view the profile and sign out. Check duplicate registration and invalid credentials are rejected.

Orders: sign in, create a demo order and verify the server-calculated total and order history. A second account must not see the first account's orders.

Repeat key journeys at desktop and mobile sizes and check keyboard navigation, errors and the frontend-to-API rewrite.

## Evidence and release

Record the commit SHA, environment, date, tester, results and defects. Obtain business-owner sign-off on the agreed criteria; CI passing alone is not UAT sign-off.

Render currently deploys the linked branch after CI checks pass. It does not wait for manual UAT approval. A separate UAT environment and approval gate are needed if sign-off must precede deployment.
