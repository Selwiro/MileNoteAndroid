# Cars & expenses

<p class="mn-page-meta">Android 1.1.0</p>

<p class="mn-lede">Each car has its own ledger. Expenses, energy use, service plans, categories and reminders all follow the current car and are never pooled across cars.</p>

## Add and switch cars

Open “Me → My vehicles”. “Add vehicle” starts the three-step “Set up my car” flow: powertrain, current mileage, then starting mileage, delivery date and whether to enable the default service plan. If you'd rather not go step by step, tap “Enter everything”.

In the full form only the vehicle nickname is required; current mileage, plate number, make / model, fuel grade, delivery date, starting mileage and vehicle image can all be left empty. For the image you can pick one from the gallery (the app compresses it on the phone), enter an image URL, or use the default illustration.

Tapping a vehicle card edits that car's details; it doesn't switch the current car. To switch, use the car name chip in the top bar, or tap “Set as current” in the vehicle list. With two or more cars, “Garage overview” appears at the top of My vehicles. It shows each car's expenses, distance, cost per km, energy use and to-dos side by side — never added together — and tapping a car switches to it.

Delete is at the bottom of the vehicle edit page. Deleting a car also deletes all its expenses, reminders and service records. There's no undo bar afterwards; if a local snapshot exists from before, look under “Roll back to before the last overwrite” in Backup & restore. You can't delete cars in demo mode.

## Expense categories

The built-in categories are Fuel, Insurance, Maintenance, Repairs, Detailing, Tolls, Parking, Fines and Accessories. The energy category's default display name follows the powertrain: “Fuel” on petrol / hybrid, “Charging” on electric, “Energy” on plug-in hybrid / EREV. They're all the same kind of record underneath.

Under “Me → Categories & items” you can rename all nine and add custom categories. Fuel, Insurance, Maintenance and Repairs are marked “Required” and can't be deleted; deleting the other built-in categories only hides them, and they can be restored from “Hidden (restorable)”. The item library is here too: Maintenance, Repairs, Detailing and Insurance each have a group of items you can multi-select, and those items can also be renamed, hidden or added.

Categories and items are managed per car. Renaming or hiding only affects what's shown and the options offered on new entries; names already stored in past records don't change.

## Add an entry

There are several ways in: the “+” in the middle of the bottom bar, “Add entry” on an empty ledger, or long-pressing the app icon and choosing “Add entry”.

1. Pick a category. Energy categories (called “Fuel” on petrol cars, “Charging” on EVs, “Energy” on plug-in hybrids and EREVs) bring up fuel and charging fields; Maintenance, Repairs and Detailing show multi-select items; Insurance lets you pick a coverage type; other categories usually only need the common fields.
2. Enter the amount paid, date and odometer, and add a note if you like. Odometer is required for service records and usually optional for other categories; the field label says which.
3. Tap “Save record”.

For fuel or charging, the amount, unit price, amount due and discount can fill each other in. The amount due follows the amount actually paid, and numbers filled in automatically can still be changed. On plug-in hybrids and EREVs you can pick “Charge” from the fuel grade dropdown to switch to charge amount, electricity price and “Full charge this time”. See [Fuel & electricity](fuel-and-electricity.md) for how the energy fields work.

If you leave halfway through, the app keeps a draft and asks next time whether to keep editing or discard it.

## View and edit records

The icon at the top right of Overview opens “Expense details”. It lists the current car's expenses by month; you can search notes, categories, amounts, mileage and more, and filter by date range and multiple categories. Tap a record to edit it; you can delete it from the top right of the edit page.

Long-press a record, or tap “Select” at the top right, to enter multi-select. The bottom shows how many are selected and their total, and lets you tap “Category” or “Delete”. After deleting a single record you can tap “Undo” in the message at the bottom; once you've switched to another car, undo is no longer available. Changing categories in bulk doesn't change amounts or dates.

## Overview

The car name at the top of Overview switches cars; the top right opens Expense details. Below are the usage stats: Expenses, Distance, Cost (per km) and average fuel economy or energy use. On plug-in hybrids the electricity figure also appears under the fuel figure.

At the top right of the stats you can pick “All”, “This month”, “Last month”, “Last 3 months”, “This year” or a custom date range. The “Trend” card below has its own range and doesn't change with the stats above. The trend can switch between “Spend” and “Distance”; spend can also switch between a monthly stacked category chart and a category ranking, while distance is drawn as a monthly line for up to the last 24 months.

Below that is “Upcoming reminders”, listing at most three upcoming service reminders. With no records, Overview shows the empty-ledger message and the “Add entry” button.

## How the numbers are calculated

- Statistics only cover the current car and group records by the date stored on each record. Changing a record's date moves it to the month or year of the new date.
- A record can be marked “Not counted as expense”. It still shows its amount in Expense details, but isn't included in total expenses, cost per km or the expense breakdown. The number of fill-ups and the fuel volume are still counted; average unit price and fuel cost leave it out.
- Costs you didn't enter, such as depreciation or loan interest, are never calculated automatically.
- Current mileage is the largest of the car's current mileage, its starting mileage and the odometers on all its records. Lowering current mileage in the car settings won't drop it below a mileage already recorded.
- Future-dated records: included in All time, not in Month or Year; the page explains this.
- An old record with an empty category shows as “Uncategorized”; the old category “维修保养” is treated as “Maintenance”.

For more on switching periods, comparisons and sharing, see [Vehicle report](reports.md).
