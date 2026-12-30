# Data check

<p class="mn-page-meta">Android 1.1.0</p>

<p class="mn-lede">Data check looks through the current car's records for entries that could throw off your statistics or clearly don't look like real data. It only reports; it never changes data on its own.</p>

Open “Me → Data check”. It only checks the current car. After an import or a backup restore, the app runs it automatically too, saying “data check found N” and offering “Check”.

## What it checks

There are 16 rules at the moment, grouped into three kinds:

- **Error:** problems that break the statistics, such as the same record appearing under duplicate IDs, an invalid date or one before 1970, an unrecognized category, an unreasonable amount, or both liters and kWh on the same record.
- **Warnings (please check):** not necessarily wrong but worth confirming. For example a service record missing its odometer, an odometer lower than before or below the starting mileage, a reminder pointing at a deleted record or missing its due information, current mileage lower than a record's reading, or starting mileage greater than current mileage.
- **Notes:** future-dated entries, and fuel expenses not counted as cost.

Data check only looks at what you've entered; it can't tell whether a fuel price or an odometer reading is true to life. It isn't a fault-diagnosis tool either.

## What to do with a finding

Every result offers actions you can take:

- **“Open”** (record or car): look at the original first and confirm it's what you want to change.
- **“Delete extra”:** when one record exists several times, keep the newer one and delete the rest; you can undo from the message at the bottom. Other fixes can't be undone.
- **“Repair”:** recalculate a service reminder's due information from the existing records.
- **“Count it”:** turn a fuel entry marked “Not counted as expense” back into cost statistics.
- **“Ignore”:** warning and note items can be ignored for now and restored later under “Ignored”. Errors can't be ignored.

Except for “Delete extra”, fixes are written immediately. Export a full backup before working through them. At most 400 results are shown at once; if there are more, deal with these and run the check again.

## Situations you're likely to hit

- You changed a record but the result didn't change: go back to Data check and tap the check again.
- An amount looks wrong: first see whether the record is marked “Not counted as expense”, then check that amount, discount and amount due are right.
- You don't want a fill-up counted as cost: set it to “Not counted as expense” in the record. That changes expenses, cost per km and the breakdown, but not the fill-up count or fuel volume.
- A record has a future date: Month and Year leave it out of the current period, All time includes it.
