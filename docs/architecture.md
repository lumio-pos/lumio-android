# Architecture

How the code of both apps is split into Gradle modules and folders. The Android developer decided this on 23 December 2026 ([LUM-145](https://kerkom.youtrack.cloud/issue/LUM-145)). The layers, the state handling and the source of truth are in [stack.md](stack.md), layer 6.

A module or folder is created with its first code. `settings.gradle.kts` lists the modules that exist.

## Modules

Both apps live in this one Gradle project.

| Module | Holds |
|---|---|
| `app-cashier` | The cashier app, with its database, sync and printing |
| `app-owner` | The owner app |
| `core-designsystem` | Design tokens, fonts, icons and shared components |
| `core-model` | Pure Kotlin: money, business date, tender type |
| `core-network` | The Ktor client, the models from `openapi.json`, and the session with its token refresh |

The package of a module is `com.app.lumio` plus the module name without `app-` or `core-`, for example `com.app.lumio.designsystem`.

Code goes into a `core-*` module only when both apps use it. `core-network` also holds the API calls that only one app makes, so that every call shares one client and one way to report errors. The database, the outbox and the sync worker stay in `app-cashier`, because the owner app is read-only and needs none of them. Each app stores its own tokens and gives them to `core-network` through an interface, because the cashier keeps them in its database ([stack.md](stack.md), layer 15).

## Folders

The code of the cashier app is in the package `com.app.lumio.cashier`:

```
cashier/
├── navigation/
├── feature/
│   ├── enrolment/
│   ├── staff/         profile pick, PIN, role permissions
│   ├── shift/         open, cash in and out, close, day close
│   ├── sale/
│   │   ├── ui/        order/ payment/ history/ refund/
│   │   ├── domain/    cart totals, PBJT, discounts
│   │   └── data/      SaleRepository, DAO, entities
│   ├── waste/
│   ├── sync/          status, blocked screen, 7-day lock rule
│   └── printer/       connect and test a printer
├── shared/
│   ├── db/            the database and its migrations
│   ├── outbox/        the queue, the worker that drains it, the saved times of the 7-day lock
│   ├── catalogue/
│   ├── stock/
│   └── printing/
└── di/
```

The owner app uses the same pattern in `com.app.lumio.owner`, with the features `signin`, `dashboard`, `sale`, `report`, `stock`, `alert` and `account`. Each tab names its pages in one class in `navigation/`, for example `StockPages`.

The texts of a feature are in `res/values/strings_<feature>.xml`. `strings.xml` keeps the app name, the sign-in and what several features use.

The application ids are not decided here. They are registered together with the signing key (O8 in [open-questions.md](open-questions.md)). Until then `app-owner` keeps `com.app.lumio`. `app-cashier` is an Android library until then, because only an application needs an id.

## Rules

- **A feature is cut by the data it owns, not by screen.** Order, payment, history and refund use the same sales tables, so they are one feature, `sale`.
- **Each feature has its own `ui/`, `domain/` and `data/`.** `domain/` exists only when the feature has business rules or another feature calls it. It imports no Android, Compose or Room code.
- **Inside a feature, `domain/` imports neither `ui/` nor `data/`, and `data/` does not import `ui/`.**
- **A feature may import the `domain/` of another feature, never its `ui/` or `data/`.** A repository that another feature calls has its interface in `domain/` and its implementation in `data/`, bound in `di/`.
- **Imports between features never form a cycle.** When an import would close one, the feature reads the tables of the other with a query in its own DAO and does not import it. `sale` needs the open shift and imports `shift/domain`. `shift` needs the sales totals and queries them.
- **`shared/` holds what several features of one app use, and imports no feature.** The exception is `shared/db/`, because the database class lists the entities of every feature.
- **A ViewModel calls a repository**, never a DAO or Ktor.
- **A local write that has to sync puts its outbox row in the same transaction.** The repository of the feature opens it. For a payment, `SaleRepository` writes the sale, the stock movements and the outbox row together, through the DAOs in `shared/stock/` and `shared/outbox/`.
- **The saved times of the 7-day lock are in `shared/outbox/`.** The worker writes the last server contact together with the sync result, and a sale saves the powered-on time. The rule that reads them is in `sync/domain`.
- **A repository pulls its own tables from the API.** `feature/sync/` starts the pulls: the staff through `staff/domain`, the catalogue through `shared/catalogue/`.

The compiler does not check the rules between folders, because the folders of an app are in one module. The review does.
