# TradeX — Complete Feature & Element Inventory

Programmatically extracted from `frontend/src/**/*.tsx` and `backend/src/main/java/**/*Controller.java` (saved in [logs/inventory.json](logs/inventory.json)).

## Summary Counts
- **Buttons (`<button>`)**: 32
- **Inputs (`<input>`)**: 21
- **Selects (`<select>`)**: 4
- **Textareas (`<textarea>`)**: 2
- **Links (`<Link>`)**: 8
- **NavLinks (`<NavLink>`)**: 2 (renders 16 desktop + 16 mobile sidebar navigation links)
- **Total Discovered Interactive JSX Tags**: **69**
- **Total Backend Controller Endpoints**: **58**

## Frontend Routes (18 routes + `*` fallback)
`/login`, `/register`, `/`, `/markets`, `/trading`, `/orders`, `/holdings`, `/watchlists`, `/heatmap`, `/simulation`, `/risk-calculator`, `/coach`, `/analytics`, `/journal`, `/news`, `/calendar`, `/learning`, `/settings`.

## Itemized Matrix
See [TRADEX_BUTTON_AND_INTERACTION_TEST_MATRIX.csv](TRADEX_BUTTON_AND_INTERACTION_TEST_MATRIX.csv) for all 69 individual test records (`UI-001` through `UI-069`).
