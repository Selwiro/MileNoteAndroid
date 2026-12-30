# Service

<p class="mn-page-meta">Android 1.1.0</p>

<p class="mn-lede">The Service page shows what's still due, lets you log a service and lets you browse past maintenance records. To complete an item, tap “Complete & log” on the item; the app schedules the next one from the date and mileage you enter.</p>

## The three sections on the page

- **Upcoming reminders:** lists only items already due or due soon. Each row has “Log service” on the right.
- **Service plan:** the car's full schedule. Tap a row for details; the plan card has “Edit plan” at the top right.
- **Maintenance records:** the wrench icon at the top right opens the history of maintenance, repairs and detailing.

An item can be due by both date and mileage; whichever comes first makes it due. If only one is set, only that one counts. “Due soon” and “Planned” on the page are just progress labels.

## The default plan

If you turned on the default plan when setting up the car, the app creates a set of items for the powertrain:

- **Petrol / hybrid:** 12 items; the first service includes oil & filter.
- **Plug-in hybrid / EREV:** 13 items; the first service includes oil & filter plus the EV system check.
- **Electric:** 6 items; the first service includes the EV system check.

The first service happens only once — afterwards no next round is created for it; the other items continue on their own intervals. These intervals are only a default template; the actual items and intervals should follow your manufacturer's requirements.

If the default plan wasn't enabled when you set up the car, you can tap “Enable default plan” or “Set up manually” on the Service page. Enabling it asks for a base date and base mileage and whether to include the first service; the form defaults to the delivery date and starting mileage.

## How due dates are calculated

- Date: last completed date + the interval in months. Mileage: odometer at the last completion + the interval in kilometers.
- Whichever comes first, by date or mileage, makes the item due. Items already past are shown as overdue.
- The “≈N days” in Upcoming reminders is estimated from your average daily distance over the last 90 days. It isn't shown when there isn't enough data or when mileage readings go backwards. Treat it as a rough guide only.
- Upcoming reminders list only due and soon-due items; the full list is in the Service plan table below.

## Complete a service

1. In Upcoming reminders tap “Log service” to the right of the item, or open the item in the plan table and tap “Complete & log”.
2. Check the date and odometer. The date defaults to today and the odometer to the current value; items are filled in from the plan, missing ones are added and any extra work you did can be added. Enter the cost from the receipt, or 0 if it was free; location and note are optional.
3. Tap “Save & complete”. The app creates a matching service record and counts it as an expense at the same time.

After saving, an ordinary item is scheduled forward from the date and odometer you entered: add the interval months to the date and the interval kilometers to the odometer. The first service ends once completed and doesn't come back. All items required by the first service must be recorded together; logging only some of them doesn't count as completing it.

Logging a service expense through “+” alone won't mark a to-do as completed and won't run the first-service logic. If that record includes items from the plan, an ordinary item's next due date is still recalculated from it, so be careful when backfilling old expenses. To properly complete an item, tap “Complete & log” on it.

## Edit the plan, or add a one-off reminder

- “Edit plan” at the top right of the plan card lets you rename items, change the interval in kilometers and months, and add your own items. After saving, the new intervals apply to items not yet completed; completed records stay as they are. Tap “Reset to default” to go back to the built-in plan.
- “Add reminder” at the top right of the Upcoming reminders card is for one-off jobs, like “Replace wiper blades next month”. Enter a title and any of date, mileage or note. It has no interval and never generates a next round. Tap an existing reminder to edit it.

## View history

The wrench icon at the top right of the Service page opens “Maintenance records”. It gathers maintenance, repair and detailing records in one place, lets you filter by type, and lets you search items, places, notes or amounts. It uses the same data as the expense ledger, so nothing needs to be entered twice.

## Not available yet

- There are no system notifications and nothing is pushed when an item becomes due. Due items appear only in the app's reminders and plan.
- There's no export to the system calendar.
- The next round is calculated from the date and odometer you enter. If you enter them wrongly, later due dates drift too; after editing a record, glance at the plan.
