# Backup & restore

<p class="mn-page-meta">Android 1.1.0</p>

<p class="mn-lede">The ledger lives only on this phone. Before you lose it, switch phones or uninstall the app by accident, you need a backup kept somewhere else that you can bring back.</p>

Open “Me → Backup & restore”. The top of the page shows the number of cars, the number of records and the time of the last full backup export. If it's been more than 30 days since a full backup, the page says so; it doesn't send a system notification and won't back up on its own.

## Export: only JSON can be restored

- **Full backup (JSON):** all cars, records, service plans and reminders, vehicle images and the rest of the ledger. It restores on another device too.
- **Expense CSV:** the current car's expense details, for reconciliation. Editing it and importing it back updates records by record ID, but it can't serve as a full backup.
- **Expense Excel (.xlsx):** two sheets, expense details and category summary, handy for totals and spreadsheets. It can't be restored.

“Last backup” on the page only counts successful JSON exports; CSV and Excel don't. In demo mode you can't export a full backup, restore or delete data; CSV and Excel can still be exported, but they contain demo data.

## Export a full backup

1. Open “Me → Backup & restore”.
2. Tap “Export full backup (JSON)”, pick a location in the system file picker, and save as “里程志备份-YYYY-MM-DD.json”. The filename is the same in every language.
3. Wait for the success message and check that “Last backup” has updated, then close the page.

Keep backups off the phone. A copy that only stays on the same phone is useless if the phone is lost or breaks. A cloud drive, memory card, computer or another device all work. The exported JSON is plain text and contains cars, expenses, places and images, so keep it safe.

## Folder backup

If you don't want to pick a location every time, set a fixed folder first:

1. Under “Folder backup”, tap “Backup folder” and pick a folder you can grant long-term access to. The app creates or uses a `milenote` subfolder inside it; picking from the default location gives `Documents/milenote`.
2. Later, tap “Back up to this folder now” and it writes that day's “里程志备份-YYYY-MM-DD.json”.
3. “Keep” offers 3, 7, 14 or 30, defaulting to 7. The app only cleans up files named “里程志备份-YYYY-MM-DD.json” and leaves all other files alone. Backing up twice on the same day overwrites that day's file.

Android 11 and later won't let you pick the root of storage or the root of Downloads; pick a subfolder inside them instead. This backup is still started by hand; the app doesn't schedule it. If the system says the folder permission has expired, pick the folder again.

## Restore from a JSON backup

1. Open “Me → Backup & restore”, tap “Restore from JSON backup” and choose a full backup you exported earlier with the system file picker. The limit is 32 MB.
2. The app reads and checks the file on the phone, then merges it into the existing data: cars and records already on the phone are kept, and whatever is in the backup but missing on the phone is added. It merges car by car instead of replacing the whole ledger, so records you've already changed aren't reverted by an old backup.
3. On success, the page shows how many cars, records and reminders were brought back. If the current car is empty, the app switches to one that has content.

After a restore the app runs Data check automatically. If an old backup has odd dates or duplicate records, the page prompts you to “Check”. A corrupt or oversized file is rejected outright and the existing data is unaffected. Older single-car backups (version 1) can also be imported and are merged into the current car.

!!! warning "Restoring is not undo"
    Restore is for bringing back missing data or moving to a new phone. It doesn't overwrite current records with an old backup. To undo recent changes, restoring an old backup won't help.

The page may also offer “Roll back to before the last overwrite”. That's the previous snapshot kept on this phone, holding the data from before the most recent WebDAV download, restore or delete. It's only available when that button appears.

## Things to remember

- Uninstalling the app or clearing its data deletes the ledger on this phone. Export a full backup before switching phones or clearing data.
- WebDAV sync keeps several devices on the same data; it's not a backup.
- Keep at least one backup off the phone and export a fresh one from time to time.
