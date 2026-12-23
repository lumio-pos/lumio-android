# Feature scope and release 1 screens (11 December 2026)

The owner confirmed the release split of this file on 11 December 2026: which features are in release 1, phase 2, phase 3 and not planned. The first slice of each release 1 feature is confirmed only where this file names a decision of the owner. The rest of each first slice stays a proposal until the owner or the team reviews it, and nobody builds that part before then. The 22 feature suggestions of the owner were sorted into releases on 11 December 2026, and the IDs F1 to F22 number those suggestions. The open points are in [open-questions.md](open-questions.md). An ID such as O2 names a question in that file. The decisions of the owner are recorded in [CLAUDE.md](../CLAUDE.md), "Fixed", and they outrank this file. Release 1 is the first release, which the earlier project research calls phase 1. It covers the Android cashier app, the read-only Android owner app and the web back office. Phase 2 and phase 3 are later releases, and these docs give no dates for them. The stack is in [stack.md](stack.md).

## Release plan at a glance

In the Apps touched column, cashier means the Android cashier. Web back office means the web app for the owner in its own repository, where outlets, catalogue, staff, devices, reports and billing are managed. The Windows and Linux cashier is not in release 1. It is built in parallel in its own repository and released after release 1, as decided by the owner on 11 December 2026.

| ID | Feature | Release | First slice | Apps touched |
|---|---|---|---|---|
| F1 | QR table ordering with instant payment | Phase 3 | A table QR opens a web menu, the customer orders and pays by dynamic QRIS, and the paid order reaches a cashier. | Public customer web page, cashier (receives the order), web back office. Not the owner app. |
| F2 | Multiple outlets per business | Release 1 | Outlets set up in the web back office, each cashier device enrolled to one outlet, owner app totals per outlet and for all outlets. | Cashier (enrolment), owner app (multi-outlet dashboard), web back office |
| F3 | Stock records | Release 1 | Per-outlet stock ledger with moving-average cost, deduction at payment, waste log, stock count and low-stock alerts. Retail items are simple: one unit and one barcode per item. | Cashier (deduction on sale, waste entry), owner app (levels, low-stock alerts), web back office |
| F4 | Stocked prep items and production batches | Phase 2 | A prep item is stocked on its own, staff log production batches, and sales deplete the prep item. | Web back office. Where a batch is logged is not stated. |
| F5 | Send orders to the kitchen or bar | Phase 2 | One printed ticket per station (bar, kitchen, pastry) with modifiers and notes. | Cashier, station printers, web back office, later a kitchen display app |
| F6 | Open and close a shift | Release 1 | A shift per till that must be open to sell. Opening float, pay-ins and pay-outs, close with counted cash and variance or a blind close, printed shift report. | Cashier, owner app (notification, read), web back office |
| F7 | Till close and settlement (tutup kasir/settlement) | Release 1 | The shift close, a day-close report per outlet and business date from synced sales with totals per tender, and manual matching of non-cash tenders by reference number. | Cashier (print when online), owner app (read), web back office |
| F8 | Staff attendance | Phase 2 | Clock in and out with the staff PIN on the cashier, and a list per outlet in the back office. | Cashier, web back office. Owner app view not stated. |
| F9 | Roles and permissions | Release 1 | Generic role templates (Owner, Manager, Cashier), cloned and edited in the back office, granted per outlet. An action the role lacks is refused. | Cashier (checks), owner app (owner login only), web back office |
| F10 | Thermal receipt printing | Release 1 | 58 mm and 80 mm ESC/POS receipts over Bluetooth Classic, USB and the built-in printer of one Sunmi family, with cash-drawer kick. | Cashier, web back office (receipt header and footer per outlet) |
| F11 | Offline selling with automatic sync | Release 1 | Custom operation log: local database and outbox, automatic ordered push, visible sync status, lock after 7 days without contact with the server. | Cashier, owner app (alerts), web back office (online-only edits) |
| F12 | Modifiers and order notes | Release 1 | Modifier groups with minimum and maximum choices, and a short free-text note per item line, printed on the receipt and on the order ticket. | Cashier, web back office (modifier groups) |
| F13 | Bring-your-own-key AI and speech to text | Not planned | Nothing at release 1. | Not stated |
| F14 | Queue feature (antrian) | Release 1 | A short daily order number printed large on the receipt and called out. | Cashier |
| F15 | Delivery and marketplace integrations | Phase 3 | GoFood through the GoBiz partner programme, with incoming orders shown on the cashier to accept or reject. | Backend, cashier, web back office |
| F16 | Payment gateway integration | Phase 2 | Dynamic QRIS through one licensed gateway, confirmed by webhook, with each tenant's own merchant account. Switched on per tenant by Lumio customer service. | Cashier, web back office (onboarding status), backend (webhooks) |
| F17 | Promotions | Release 1 | Named discounts that a manager creates and a cashier picks, plus manual line and cart discounts for roles with that permission. | Cashier, owner app (discount totals in reports), web back office |
| F18 | Customer management and loyalty | Phase 2 | An optional module: customer by phone number, points on net spend, consent, export and delete. | Cashier, owner app (read), web back office |
| F19 | Staff user management | Release 1 | Staff, 6-digit PINs, roles, outlets and devices managed online in the web back office. | Cashier (PIN unlock), web back office. Not the owner app. |
| F20 | Employee discount | Release 1 | A preset staff discount with the staff member named, and staff meals in the waste log. | Cashier, owner app (report), web back office |
| F21 | Vouchers | Phase 2 | Discount codes as a promo type in the phase 2 promotions engine. | Cashier, web back office |
| F22 | Digital receipts by WhatsApp and email | Phase 2 | A wa.me link or an email with a link to a hosted receipt page, sent after the sale syncs. Switched on per tenant by Lumio customer service. | Cashier, public receipt page, web back office (sender settings) |

## Release 1 in detail

### F2 Multiple outlets per business

- **First slice.** The owner adds outlets in the web back office (name, address, time zone, business-day cut-off, receipt header and footer). Each cashier device is enrolled to one outlet. Stock, shifts and day totals are per outlet. Catalogue, roles and staff are shared at tenant level, and staff are assigned to outlets. Assessment: each outlet can switch items on or off and has its own list of non-cash tenders (for example its own static QRIS or EDC), while per-outlet prices wait for phase 2. The tenant sets one PBJT rate and an outlet can override it, as decided by the owner on 17 December 2026. One switch per tenant says whether item prices include PBJT, and each item has a PBJT flag, on by default, as decided by the owner on 18 December 2026.
- **Later.** Stock transfers between outlets and per-outlet prices (phase 2). Central kitchen and transfer pricing (phase 3). Legal-entity screens for groups with several tax numbers. Cross-outlet stock views.
- **Depends on.** The tenant model decided by the owner on 10 December 2026: tenant, optional legal entity, outlet, device, and no brand level. Device enrolment codes bound to an outlet. A business date per outlet. Per-outlet availability and tender lists. Roles granted per outlet. Web billing that counts outlets. A staff member can work in several outlets, and the PBJT rate is held per tenant with an outlet override, as decided by the owner on 17 December 2026.
- **Android apps.** The cashier has an enrolment screen where a manager enters a code that binds the device to one outlet. The owner app shows totals for all outlets and for each outlet. The subscription is counted per outlet, so adding or removing an outlet changes it. That change goes through web billing only, never through the apps, as decided by the owner on 10 December 2026. Assessment: outlet settings and staff assignment are online-only, which goes one step beyond the online-only list the owner gave.

### F3 Stock records

- **First slice.** A per-outlet stock ledger with moving-average cost. Goods received without a purchase order. Deduction at payment, for direct items and for recipe ingredients. A write-off and waste log with reasons. A stock count (opname) against a frozen snapshot, with variance. Low-stock alerts pushed to the owner app. Negative stock is allowed and flagged. Each item has a stock-tracked flag.
- **Later.** Purchase orders, supplier debt and transfers (phase 2). Stocked prep items (F4, phase 2). Lots, expiry and FEFO, and serial numbers (phase 3).
- **Depends on.** A catalogue with a base unit and exact unit conversion. Versioned recipes. Sale ops synced as stock movements (F11). Online refunds that restock. A stock.adjust permission (F9). The role decides who may adjust or count stock. Retail is simple in release 1, as decided by the owner on 11 December 2026: single items, one unit and one barcode per item, no variants and no kasbon. Negative stock for retail: waits on O36.
- **Android apps.** The cashier deducts stock at payment as part of the sale and records waste with a reason code. The owner app shows on-hand stock per outlet and low-stock items. Goods receipt, stock counts and stock reports live in the web back office. The owner decided the F&B rules on 10 December 2026: deduct stock at payment, allow and flag negative stock, moving-average cost, and recipes versioned from the first release.

### F6 Open and close a shift

- **First slice.** A shift belongs to the till (the cashier device), not to a person, and records who opened and who closed it. Selling needs an open shift. Both were decided by the owner on 11 December 2026. Open a shift on the device with the opening float. Record pay-ins and pay-outs with a reason. Close with the counted cash. The app shows expected, counted and variance, or hides the expected amount (blind close) when the role lacks that permission. Expected totals per non-cash tender. A cash refund made in the cashier app, online only, comes out of the open shift. For a cash refund made in the web back office, the API contract of `lumio-api` has the manager name an open shift of the sale's outlet, so the expected cash of that shift drops (C17 in its `docs/contract/questions.md`). The shift report prints, syncs and pushes "shift closed" to the owner app. Assessment: open and close must work offline because selling does. Assessment: an open shift can still be closed when selling is blocked by the 7-day lock or a lapsed subscription.
- **Later.** A denomination count, handover between people on one till, and a link to attendance (F8).
- **Depends on.** Device enrolment. Staff PIN unlock. A permission for blind close (F9). The tender configuration. The online refund flow. A business date per outlet. Cash-drawer kick through the printer (F10). The PIN rules decided by the owner on 11 December 2026 (see F19). What happens to an open shift when selling is blocked: waits on O37.
- **Android apps.** The cashier has the screens to open a shift, record cash in or out, and close the shift, and it prints the shift report. The owner app gets the "shift closed" notification and reads shift reports. The web back office also shows shift reports.

### F7 Till close and settlement (tutup kasir/settlement)

- **First slice.** The owner decided on 11 December 2026 that till close in release 1 is the shift close, a day-close report per outlet and business date with totals per tender, and manual matching of non-cash tenders by reference number. The other details below are a proposal. A day-close report per outlet and business date, built from synced sales. It shows totals per tender. Manual non-cash tenders are listed with their reference numbers, so they can be matched by hand against the bank statement or EDC slip. It also shows PBJT, service charge, rounding, discounts, refunds and shift variances. It shows when each device of the outlet last synced, because the server cannot see unsynced sales on an offline device. Assessment: the report is online only, because it is built from server data of every device.
- **Later.** A day lock after close, export, automatic reconciliation against gateway settlements once F16 exists, and accounting export (phase 2).
- **Depends on.** F6 shifts. A tender model with reference and fee fields. A business-day cut-off per outlet. Daily rollups. The last-sync time per device (F11). The role decides who may close the day.
- **Android apps.** The cashier prints the day close when online. The owner app reads it. The owner decided on 10 December 2026 that there is no payment gateway at launch, so non-cash money is matched by hand.

### F9 Roles and permissions

- **First slice.** Generic role templates Owner, Manager and Cashier, which a tenant clones and edits, as decided by the owner on 11 December 2026. The defaults for a cafe are tuned after the owner's interview with the head bar. Permissions are fixed strings in code. In the back office the owner clones a template and switches permissions on or off, which is how a bigger cafe gets different roles. Roles are granted per outlet. No action needs a supervisor approval, and an action the role lacks is refused, as decided by the owner on 17 December 2026. Role snapshots sync to devices for offline checks.
- **Later.** Kitchen and Warehouse roles with phase 2 kitchen routing and purchasing. Amount limits per role if needed.
- **Depends on.** The PIN rules decided by the owner on 11 December 2026 (see F19). Identity built in-house in Rust, as decided by the owner on 10 December 2026. An audit log. Role snapshots in sync (F11).
- **Android apps.** The cashier checks permissions offline against the synced role snapshot and refuses an action the role lacks. The owner app has the owner login only. Role editing happens in the web back office and is online-only.

### F10 Thermal receipt printing

- **First slice.** On Android: 58 mm and 80 mm ESC/POS receipts over Bluetooth Classic and USB, plus the built-in printer of one Sunmi family, cash-drawer kick through the printer, and a test print. An order ticket (order number and notes) as a second slip on the same printer, which the outlet can switch off, as decided by the owner on 11 December 2026. Printing on the Windows and Linux cashier, including cable printing on Windows, comes with that cashier after release 1. Assessment: printing needs no internet, so it works offline.
- **Later.** LAN printers, station printers for kitchen and bar (phase 2), iMin devices, label printing, logo and QR on receipts, and Bluetooth printing on Windows if wanted.
- **Depends on.** The minimum hardware list: waits on O2. A Sunmi partner or developer account. A per-printer check of Classic SPP versus BLE on the device. Receipt content from the tax, rounding and tender rules. What is ported from the team's existing cashier app: waits on O25. The existing Rust ESC/POS encoder can be reused by the desktop cashier, which is written in Rust, if the port from the existing app is allowed.
- **Android apps.** The cashier has a screen to connect and test a printer, and it prints and reprints receipts. The receipt header and footer per outlet are set in the web back office. Printer research is in [research/hardware-and-media.md](research/hardware-and-media.md).

### F11 Offline selling with automatic sync

- **First slice.** The cashier syncs through a custom operation log built in the Rust API, as decided by the owner on 11 December 2026. A local database and an outbox on each cashier. Sales, shift events, waste entries and stock movements queue offline. They push automatically and in order when the connection returns, idempotent per device and sequence. Catalogue, staff and role data are pulled by cursor. A visible sync status shows the count of unsynced sales and the days left before the lock. The device locks after 7 days without contact with the server, and the device clock cannot extend that. Refunds, catalogue edits and staff management are blocked offline. Assessment: the day close is blocked offline too, because it is built from server data. Sign-out is blocked while sales are unsynced. The owner gets an alert when a device has gone too long without syncing. Assessment: the server sees only a device's last contact, not its pending sales.
- **Later.** LAN mode for shared open bills (phase 2), and handling of shared records edited offline.
- **Depends on.** A device credential and enrolment. The PIN rules decided by the owner on 11 December 2026 (see F19). How the lock counts time across a reboot: waits on O13. Assessment: the Windows and Linux cashier, released after release 1, is written in Rust and shares no Kotlin code with the Android apps, so it needs its own sync client.
- **Android apps.** The cashier holds the local database and outbox, shows the sync status, and enforces the lock. The owner app shows the alert for a device that has not synced. The owner decided on 10 December 2026 that a device may sell offline for 7 days before it locks, and that refunds, catalogue edits and staff management are online-only at first. The owner also decided that LAN mode is not part of the launch. Sync research is in [research/local-data-and-sync.md](research/local-data-and-sync.md).

### F12 Modifiers and order notes

- **First slice.** Modifier groups with minimum and maximum choices (size, hot or iced, sugar level, add-ons). Each option has a price change and an optional recipe change. A free-text note per item line, printed on the receipt. Assessment: the note is short and has no effect on price or stock. The note also prints on the order ticket, a second slip on the same counter printer that the outlet can switch off, as decided by the owner on 11 December 2026. Modifiers and notes work offline as part of the sale.
- **Later.** Preset note buttons, a note per order, routing of notes to stations (F5), customer-entered notes through QR (F1), and voice entry (F13).
- **Depends on.** The catalogue. Versioned recipes. Snapshots on the sale line. F10 for printing. Whether drink size is a modifier or a separate variant item: waits on O23.
- **Android apps.** The cashier has a screen to choose options and add a note for an item, and it enforces the minimum and maximum per group. Modifier groups are defined in the web back office.

### F14 Queue feature (antrian)

- **First slice.** The owner decided on 11 December 2026 that the queue feature in release 1 is a short daily order number printed large on the receipt and called out. The order ticket carries the number too. Assessment: the number is generated on the device as a device letter plus the device's own daily sequence, reset at the device's reading of the business-day cut-off. In this assessment, the server stores the number for display only and does not key uniqueness on the business date it derives at ingest, so clock differences cannot make a valid offline sale collide.
- **Later.** A screen that calls numbers (phase 2, with kitchen display and LAN), calling by name, a waiting list for tables, and reservations (phase 3).
- **Depends on.** F10 printing. Device-prefixed numbering.
- **Android apps.** The cashier generates the number, shows it with the order and prints it on the receipt. The owner's decision has no switch for the number. Only the order ticket can be switched off per outlet (F10).

### F17 Promotions

- **First slice.** Named discounts that a manager creates in the back office and a cashier picks, as decided by the owner on 17 December 2026. Manual discounts per line and per cart, in percent or rupiah, for roles with the manual discount permission, which the Cashier template does not have. No discount has a ceiling. List price, applied price, discount and the staff member who applied it are stored on the sale line. Discounts reduce the PBJT base. Retail has no price levels in release 1, as decided by the owner on 11 December 2026.
- **Later.** The full engine in phase 2: automatic rules, buy X get Y, bundle price, happy hour, minimum spend, member price, stacking policy, outlet filters, and an effectiveness report.
- **Depends on.** The order of PBJT and service charge, where the sources conflict: waits on O15. Presets synced to devices (F11). These discounts are the promotions of release 1, as decided by the owner on 18 December 2026.
- **Android apps.** The cashier has a screen to apply a preset, or a manual line or cart discount when the role has the permission. The owner app shows discount totals in reports.

### F19 Staff user management

- **First slice.** Staff management happens in the web back office, as decided by the owner on 11 December 2026. There the owner adds a staff member (name, PIN, email invite where the person has an email), assigns a role and outlets, resets a PIN, deactivates a staff member and sees the audit trail. Cashier devices are enrolled and revoked there too. All changes are online-only and sync to devices. The owner decided the PIN rules on 11 December 2026: every PIN has 6 digits, easily guessed PINs such as 123456 and 000000 are rejected, a PIN works only on a device enrolled to the outlet, and repeated wrong PINs lock the profile. An email is required only for people who sign in to the back office (owner, manager), so a cashier may have no email. The number of wrong PINs before the lock and how a locked profile is released wait on T6. The earlier project research on identity recommends a lock after five wrong PINs and disabling after ten until a manager reset.
- **Later.** Staff edits from the owner app, offboarding rules, and per-person reports.
- **Depends on.** PIN rules. Roles (F9). Identity built in-house in Rust, as decided by the owner on 10 December 2026. An audit log. Device enrolment.
- **Android apps.** The cashier shows the staff profiles of the outlet. A staff member picks their name and enters the 6-digit PIN without typing an email, and the cashier verifies PINs offline against the synced data. The owner app has no staff screens, because it is read-only at launch. Sign-in research is in [research/network-and-auth.md](research/network-and-auth.md).

### F20 Employee discount

- **First slice.** A preset discount for staff that the cashier applies, with the staff member picked from the staff list and the usual role permission. A free staff meal goes in the waste log with the staff-meal reason instead. Reports show staff discounts per cashier.
- **Later.** Caps per person per day or month, a staff price level, and payroll deduction.
- **Depends on.** F17 preset discounts. The F19 staff list. Role permissions (F9). Waste log reasons. The rules for the staff discount: waits on O22.
- **Android apps.** The cashier applies the staff discount from the discount screen and records staff meals on the waste screen. The owner app shows staff discounts in reports.

## Screens for release 1

### Cashier app

| Screen | What the person does there | Features | Notes |
|---|---|---|---|
| Enrol this device to an outlet | A manager enters the short-lived enrolment code from the back office to bind the tablet to one outlet. | F2, F11, F19 | Online only. The code is valid for minutes and bound to one outlet. |
| Unlock the till with a staff PIN | A staff member picks their profile name and enters their 6-digit PIN to start or take over selling, without typing an email. | F9, F19, F6, F11 | Works offline against the local PIN verifier, only on a device enrolled to the outlet. Repeated wrong PINs lock the profile. The threshold and the release wait on T6. |
| Open a shift | The cashier counts and enters the opening float before selling. | F6 | Selling needs an open shift, which belongs to the till and records who opened it, as decided by the owner on 11 December 2026. |
| Build an order | The cashier finds items by photo grid, category, search or barcode scan and builds the cart, and can remove a line or cancel the order before payment. | F3, F12, F14, F17, F9, F11 | The owner asked on 11 December 2026 for a UI that shows photos, read here as product photos. Barcode scanning by HID scanner or camera. Assessment: basic retail needs scanning. Retail is simple in release 1: one barcode and one unit per item and no variants, as decided by the owner on 11 December 2026. Cancelling before payment is permission-gated and logged, because the earlier project research names voids as a fraud surface. Assessment: the screen shows the sync status chip and a negative-stock flag. |
| Choose options and add a note for an item | The cashier picks size, temperature, sugar level or add-ons and types a short note. | F12 | Enforces the minimum and maximum per modifier group. Assessment: the note has a length cap. |
| Apply a discount | The cashier picks a preset, applies a staff discount with the staff member named, or gives a manual line or cart discount. | F17, F20 | A manual discount needs its permission in the role. |
| Take payment | The cashier takes cash with change, records a manual non-cash tender with an optional reference, or splits across tenders. | F7, F11, F6 | Tenders come from the outlet's tender list. The owner decided on 10 December 2026: cash plus configurable non-cash tenders (EDC card, EDC QRIS, static QRIS, bank transfer) confirmed by the cashier with an optional reference number. No gateway screen at launch. No customer debt (kasbon) in release 1. |
| Print or reprint the receipt | The cashier prints the receipt with the order number and notes, or reprints one marked as a copy. | F10, F14, F12 | Also prints the order ticket (order number and notes) as a second slip on the same printer, unless the outlet switched it off. Reprints are logged. |
| Find a past sale | The cashier looks up an earlier sale on this device to reprint it or, when online, open the refund flow. | F10, F11 | The refund button is disabled offline, because refunds are online-only. |
| Refund a sale | The cashier picks lines, gives a reason, chooses the tender to pay back, and marks items as restocked or wasted. | F6, F7, F3, F9, F11 | Online only, for a role with the refund permission. Not one of the owner's suggestions. It is included because the owner's online-only rule for refunds assumes refunds exist at launch, and the earlier project research lists returns in phase 1. A cash refund comes out of the open shift. A refund can also be made in the web back office (F6). |
| Record cash in or out | The cashier records money taken from or added to the drawer during the shift, with a reason. | F6 | Needs its permission in the role. |
| Record waste or a staff meal | Staff record spoiled, remade or comped items and staff meals with a reason code. | F3, F20 | The earlier project research does not say which app logs waste. Assessment: a counter needs it at the till. |
| Close the shift | The cashier counts the drawer, sees or does not see the expected amount, explains any variance and prints the shift report. | F6, F7 | Blind close when the role lacks the permission. Works offline. Pushes "shift closed" to the owner app after sync. |
| Close the day | The person closing reviews and prints the day report per tender for the outlet. | F7 | Online only. Shows when each device of the outlet last synced, because the server cannot see sales still held on an offline device. |
| Check sync status | Staff see whether sales are uploaded, how many are pending and how many days remain before the offline lock. | F11 | Also explains why refunds, edits and the day close are unavailable offline. |
| Selling is blocked | Staff see why selling stopped (7-day offline lock or a lapsed subscription), what still works and how to fix it. | F11, F6, F7 | Assessment: closing the open shift and printing reports still work. Points to the web for billing only, with no prices or purchase links, as decided by the owner on 10 December 2026. After a lapse the tenant is read-only: selling is blocked, reports and export stay available. |
| Connect and test a printer | A manager pairs a Bluetooth printer, picks a USB or built-in Sunmi printer, sets the paper width and prints a test page. | F10 | Includes a cash-drawer kick test. |

### Owner app

| Screen | What the person does there | Features | Notes |
|---|---|---|---|
| Sign in as the owner | The owner signs in with email and password or Google. | F19, F9 | No staff PIN in the owner app, per the earlier project research on identity. |
| See today's sales across outlets | The owner checks sales for all outlets or one outlet, and when each device last synced. | F2, F7, F11 | Live updates by SSE, per the backend stack. Read-only. Totals include only synced sales. |
| Read shift and day reports | The owner reads shift variances, day totals per tender, refunds and discounts per cashier. | F6, F7, F17, F20 | No edit at launch. The owner decided on 10 December 2026 that the owner app is read-only at launch. |
| Check stock levels and low-stock items | The owner sees on-hand stock per outlet and which items are low or negative. | F3 | Read-only. |
| Read alerts | The owner sees notifications for shift closed, low stock and a device that has gone too long without syncing. | F6, F3, F11 | Pushed by FCM, per the earlier project research on the backend. |

## Later phases

### Phase 2

- **F4 Stocked prep items and production batches.** The owner confirmed on 11 December 2026 that stocked prep items and production batches stay in phase 2. Release 1 has recipes that are mixed per order only. Assessment: the head bar interview should still check whether the first cafes need stocked batches from day one.
- **F5 Send orders to the kitchen or bar.** The owner decided on 10 December 2026 that kitchen routing waits for phase 2, and that LAN mode is decided in phase 2 with tables and kitchen display.
- **F8 Staff attendance.** The owner already puts it in the next phase. It reuses the PIN and shift flows of release 1. Whether a PIN clock-in is enough, or photo or location proof is needed, waits on O29.
- **F16 Payment gateway integration.** The owner decided on 10 December 2026 that there is no gateway at launch, and that dynamic QRIS and ECR-linked EDC are phase 2. The owner decided on 11 December 2026 that Lumio customer service switches it on for a tenant that asks, and a tenant cannot switch it on alone. The owner did not say whether this costs extra, so the one-plan decision of 10 December 2026 is unchanged. Assessment: this needs a per-tenant feature switch that only platform staff can set. The gateway also needs a legal view on the funds flow. Whether the counsel review before launch covers it waits on O34.
- **F18 Customer management and loyalty.** Loyalty and wallet are phase 2 in the earlier project research. Assessment: customer data brings controller and processor duties under PP 33/2026 from 16 January 2027, so the module should arrive together with the privacy tools. Points only, or also a wallet and member tiers, waits on O30.
- **F21 Vouchers.** The earlier project research puts vouchers in v2 inside the promotions engine. Single-use codes cannot be enforced across devices offline. Whether a voucher is a discount code, a gift voucher or both waits on O31.
- **F22 Digital receipts by WhatsApp and email.** Phase 2 in the earlier project research. The owner decided on 11 December 2026 that Lumio customer service switches them on for a tenant that asks, and a tenant cannot switch them on alone. Whether a wa.me link is enough, or the system must send the message itself, waits on O32.

### Phase 3

- **F1 QR table ordering with instant payment.** Assessment: every part it rests on is phase 2 (tables, kitchen routing, dynamic QRIS through a gateway). Assessment: a paid order needs a live server-to-cashier channel first, because the cashier pulls data by cursor and the only live channel in the backend is the owner dashboard stream. Whether the QR page refuses orders when no till of the outlet is online waits on O35. Like F16, it needs a legal view on the funds flow (O34).
- **F15 Delivery and marketplace integrations.** Phase 3 in the earlier project research, and each platform needs a partner agreement. Assessment: until then a tenant can ring delivery orders by hand with a manual tender named after the platform. The owner decided on 11 December 2026 that GoFood is the first integration built after release 1, ahead of the payment gateway, digital receipts and accounting export. Assessment: F15 stays in phase 3 in the confirmed release split, so only the order of integration work changes. Assessment: the GoBiz partner agreement takes time to obtain, so the application should start early.

### Not planned

- **F13 Bring-your-own-key AI and speech to text.** Unscheduled until the owner names a use case, which is not a refusal. No owner answer rules it in or out. Assessment: cloud speech would not work offline, which clashes with an offline-first cashier. What it should do, on which screen, and whether it must work offline waits on O33.

## Notes

- The owner decided the meanings of F7 and F14 on 11 December 2026, and both stay in release 1.
- Release 1 also needs work that the owner's decisions assume but the suggestion list does not name: registration and login, web billing with the 30-day trial, the grace period and read-only lapse, the business-type wizard for retail and F&B, a catalogue with modifiers and recipes, PBJT and tender settings, and online-only refunds. On the Android side this adds the refund screen and the "Selling is blocked" screen.
- Retail items from the earlier project research's phase 1 are not in release 1: several barcodes per item, multi-unit, price levels and kasbon, as decided by the owner on 11 December 2026. Variants are not in release 1 either. Assessment: quantity tiers, which the decision does not name, fall outside simple retail too.
- The web back office is a separate web app for the owner in its own repository, `lumio-web`. The owner decided on 11 December 2026 that it is the full back office of release 1. It carries much of release 1: registration, billing state, outlets, catalogue, modifiers, recipes, staff, roles, devices, goods receipt, stock counts and reports. The Android apps have no screens for these. Refunds are made there too, besides the cashier app.
- The owner app is read-only at launch. Staff edits, refunds and discounts cannot be done from it.
- The owner decided on 10 December 2026 on one plan with everything included. Every feature reaches every tenant. The payment gateway (F16) and digital receipts (F22) are switched on for a tenant by Lumio customer service, as decided by the owner on 11 December 2026. The wizard's module flags and per-tenant switches decide what each business sees. F12 modifiers and F14 matter mainly to F&B.
- The owner decided on 10 December 2026 that billing is web-only. The Android apps show no prices and no purchase links.
- Assessment: the server returns the subscription state (trial, active, grace, read-only) to devices on every sync, so the cashier can stop selling after a lapse.
- The earlier project research does not say what happens to an open shift when the subscription lapses or a device hits the 7-day lock. The "Selling is blocked" screen assumes, as an assessment, that the shift can still be closed and reports printed. The question is O37.
- The Windows and Linux cashier is not in release 1. It is built in parallel in its own repository, `lumio-desktop`, and released after release 1, as decided by the owner on 11 December 2026. It is built with GPUI, a Rust UI framework, so it is written in Rust and shares only contracts and test vectors with the Android apps (layer 27 in [stack.md](stack.md)).
- Older planning text that puts "cash and QRIS through one gateway" in phase 1 predates the owner's decision of 10 December 2026. That decision wins: no gateway at launch.
- Assessment: release 1 is large for one Android developer. What release 1 drops if it must shrink waits on O24.
