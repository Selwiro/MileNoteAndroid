# FAQ and limitations

<p class="mn-page-meta">Android 1.1.0</p>

<p class="mn-lede">Look here first. If that doesn't solve it, open an issue on GitHub Issues with your phone model and version number.</p>

## Where is my data, and could I lose it?

The ledger is a single JSON file in the app's private directory on this phone. It isn't uploaded to a developer server by default, and there's no account. Uninstalling the app, clearing its data, or switching phones without a backup all lose the data. Export a JSON backup from “Me → Backup & restore” and keep it off the phone.

## How do I move to a new phone?

On the old phone export a full backup (JSON). Install the same or a newer version on the new phone, then open “Me → Backup & restore” and tap “Restore from JSON backup”. Restoring merges and won't overwrite records already on the new phone. If you want two devices kept in line, use [WebDAV sync](webdav.md), but it can't replace backups.

## Why is fuel economy or electricity use “—”?

Fuel economy is calculated over complete full-tank intervals, and electricity use over full-charge intervals. You need at least two records with an odometer and a fuel or charge amount, and the second one must be a full tank or full charge, before an interval exists. The first only sets the baseline, and partial fill-ups accumulate until the next full one. See [Fuel & electricity](fuel-and-electricity.md) for details.

## Why doesn't spending match what I expected?

Check three things first: only the current car is counted; only expenses counted as cost are included; and depreciation, loan interest and anything you haven't entered is never added automatically. Once a record is set to “Not counted as expense” it still shows in Expense details but is left out of spending and cost per km. Future-dated records count only in All time, not in Month or Year.

## Why didn't the odometer go down after I edited records?

Current mileage is the largest of the car settings, the starting mileage and the odometers of all records. Lowering the current mileage in the car settings won't make the highest recorded reading smaller. To correct a whole stretch of mileage, check the related records and the vehicle settings.

## Why didn't restoring an old backup revert my recent changes?

Restore merges: existing cars and records are kept, and only what's in the backup but missing on the phone is added. It doesn't overwrite the whole ledger or roll back versions. To undo recent changes you can't rely on importing an old backup; to undo a single deletion, use “Undo” in the message at the bottom right after deleting.

## Why didn't I get a notification when a service was due?

The current version has no system notifications and no scheduled background tasks. Due items show only on the Service page in the app. The app doesn't export the plan to the system calendar either.

## Why doesn't WebDAV sync in the background?

Sync runs only in the foreground: once when you open or return to the app, and again a little while after local changes; it stops when you leave. To be sure two devices are in line, open the app and tap “Sync now”. For conflicts and encryption, see [WebDAV sync](webdav.md).

## I forgot the WebDAV encryption password — now what?

It can't be recovered. The encryption password is stored only in that phone's Android Keystore, and the developer has no copy. Usually the only way back is to recover unencrypted data from another device or an old backup and upload it again. Keep the encryption password separately in a password manager.

## What's missing on EVs?

EVs don't show the fuel price card and don't request location; there's no charging receipt scanning in Add entry. The home screen shortcut “Scan receipt” is still there, but it only opens the ordinary “Add entry” and says fuel receipt scanning isn't supported. There's also no battery health analysis, range estimate or charger price comparison for now. Recording charge amount, electricity price and the full flag by hand still calculates electricity use normally.

## Can I use it on a tablet or in landscape?

The layout is for phones in portrait, and the app is fixed to portrait, with no tablet or landscape two-pane interface. The system font size can be increased; at larger sizes some pages wrap or scroll.

## Updates won't install — why?

APKs built with different signing keys can't be installed over each other. Install the new version with the same signature from the [website](https://selwiro.github.io/MileNoteAndroid/en/) or [GitHub Releases](https://github.com/Selwiro/MileNoteAndroid/releases). If you have to uninstall, back up first: uninstalling clears the data on this phone.

## Are fuel prices today accurate?

The prices and price direction on the card are for reference; the data source and caching are explained on the card. Forecasts aren't official price-change notices, and the actual price is whatever the station displays. The card only appears in the Chinese interface and on cars that can refuel.

## What are the known limitations?

- No account-based real-time sync; WebDAV only runs in the foreground.
- Service due dates are only shown in the app; there are no system notifications.
- The app is fixed to portrait, with no tablet or landscape two-pane layout.
- EVs don't support charging receipt OCR, battery health analysis or range estimates yet.
- Fuel prices and their direction are for reference only.
- Cost statistics are based only on what you've entered; depreciation, loan interest and the like aren't added automatically.
- With WebDAV encryption off, the remote file is plain JSON; the encryption password stays only on this phone and can't be recovered.
- Receipt scanning can make mistakes; check the result yourself before saving.
- APKs with different signatures can't be installed over each other.
