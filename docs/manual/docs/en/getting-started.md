# Getting started

<p class="mn-page-meta">Android 1.1.0</p>

<p class="mn-lede">The powertrain, current mileage and starting mileage are used to calculate fuel economy, electricity use, cost per kilometer and service due dates. Enter them accurately when you first set up a car and you won't need to change them later.</p>

## Install

Download the APK from the [official website](https://selwiro.github.io/MileNoteAndroid/en/) or [GitHub Releases](https://github.com/Selwiro/MileNoteAndroid/releases). MileNote supports Android 8.0 and later. The first time you install an APK from a browser or file manager, Android may ask whether to allow installing unknown apps.

There is no sign-up or login. The ledger stays on this phone by default; uninstalling the app or clearing its data deletes it too, so remember to back it up once you start using it.

The bottom bar is “Overview”, “Fuel” / “Energy”, “+”, “Service” and “Me”. On petrol cars the second tab is “Fuel”; on plug-in hybrids and EVs it's “Energy”. “+” isn't a page; it's the button for adding an entry.

### How updates work later

- **Manual update:** go back to the [website](https://selwiro.github.io/MileNoteAndroid/en/) or [GitHub Releases](https://github.com/Selwiro/MileNoteAndroid/releases), download the new APK and install it over the old one. New and old versions use the same signing key, so the ledger and settings are kept.
- **Updates with Obtainium:** you can install [Obtainium](https://obtainium.imranr.dev/) separately (an open-source updater, not part of MileNote). In Obtainium, tap “Add” at the bottom right, paste `https://github.com/Selwiro/MileNoteAndroid` and confirm; it will offer new versions for download and installation. Obtainium picks only stable releases by default — don't turn on prereleases. It's an optional way to update; not installing it doesn't affect manual downloads or “Check for updates” inside MileNote.

## Set up your car first

A new ledger's Overview shows “Start with your first record”. Tap “Set up my car” and follow three steps:

1. **How does this car get energy?** Choose “Petrol / hybrid”, “Plug-in hybrid / EREV” or “Electric”. Petrol is selected by default. This choice changes which fields appear when you add an entry, how energy use is calculated and how many service items you get, so pick carefully.
2. **Current mileage.** You can continue without it, but cost per kilometer and remaining service distance need it, so enter it if you can.
3. **Starting mileage, delivery date and service plan.** Starting mileage can't be greater than current mileage. The delivery date is the time base for service. “Enable the default service plan” is on by default; if both mileage fields are empty, the switch can't be turned on.

If you'd rather not go step by step, tap “Enter everything” to open the full add-vehicle form and fill it in at once. The car is saved when you tap “Done” on step 3. Without a delivery date, the default plan uses today as its base date; if starting mileage is empty or 0, current mileage is used.

With the default plan turned on, the app creates 12, 13 or 6 items for petrol, plug-in hybrid or electric, each with one first service. See [Service](maintenance.md) for the items.

## Log your first entry

1. Tap “+” on the bottom bar and pick a category.
2. Enter the date, amount and odometer. The labels show which fields are required this time and which are optional. If you pick an energy category (on petrol cars it's “Fuel”, on EVs “Charging”, on plug-in hybrids and EREVs “Energy”), also enter the fuel or charge amount, the unit price and “Filled up this time” / “Full charge this time”. The station and note are optional.
3. Tap “Save record”.

Fuel economy and electricity use are calculated over complete tank-to-tank (or charge-to-charge) intervals. The first fill-up or full charge usually just sets the baseline; enter every fill-up and charge as it happens, especially the full flag, so later figures are accurate. On plug-in hybrids and EREVs you can also pick “Charge” from the fuel grade dropdown; the form switches to charging fields.

If you leave halfway through, the app keeps a draft and asks next time whether to continue or discard it. If you made a mistake, find the entry in Expense details on Overview and edit it.

## Demo mode

To look around first, open “Me → Try demo mode”. It has three virtual cars (petrol, electric, plug-in hybrid) and sample records. Changes in demo mode never go into your real ledger, and they're undone when you leave. In demo mode you can't export a full backup, restore or delete data.

## Next

- Look at the plan under [Service](maintenance.md) and check whether the items suit your car.
- Export a full backup from [Backup & restore](backup-and-restore.md) and keep it off the phone. The app won't back up for you automatically.
