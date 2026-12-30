# Data & privacy

<p class="mn-page-meta">Android 1.1.0</p>

<p class="mn-lede">MileNote has no account and doesn't send data to a developer server. Records stay on your phone by default; only the online features you turn on or use contact the corresponding service.</p>

## Where data is stored

The ledger lives in the app's private directory as a `version:2` JSON file, with vehicle images embedded in it as data URLs. Saving writes a temporary file first and then replaces the old one, so a power cut or crash halfway through doesn't corrupt the whole file.

There are no accounts, subscriptions, ads or analytics. Uninstalling the app or clearing its data deletes the ledger and settings on this phone; before switching phones, export a full backup from “Me → Backup & restore” and keep it off the phone.

To wipe data, open “Me → Backup & restore” and tap “Delete all data”, then type the confirmation text shown. It only clears this phone; files already uploaded to WebDAV have to be deleted by you on the server. Changes in demo mode never go into the real ledger and are undone when you leave.

## App permissions

The app requests only two permissions:

- **Network:** checking for updates, fuel prices and WebDAV sync that you configure yourself.
- **Approximate location:** only used to decide the city for fuel prices. Everything else works without it; the fuel price card shows that location is off and keeps a known or default city.

There's no camera permission. Receipt scanning uses the system photo picker and only reads the image you pick. There's no notification permission, so service due dates never trigger system notifications.

## Which features go online

- **Check for updates:** tapping “Me → About → Check for updates” requests GitHub and only reads version information; no ledger content is sent.
- **Fuel prices today:** only shown in the Chinese interface, for cars that can refuel. Fetching downloads only the national static fuel price JSON and the adjustment calendar over HTTPS; the request carries no parameters and sends no province, city, ledger, records, images or location coordinates. Location is used only on the phone to pick the matching price from the national data.
- **WebDAV sync:** connects only to the server and file address you enter, uploading, downloading or merging according to your settings. Release builds only accept HTTPS. See [WebDAV sync](webdav.md).

If you don't use these features, nothing goes online in the background for accounts, push or analytics. The app has no scheduled background sync task either.

## What happens on the phone

File import, backup restore, receipt text recognition and reading seven-segment pump displays all happen on the device; raw files and images are never uploaded to a developer server. Receipt images are processed only in memory and are never saved to the ledger or kept for the next scan.

The Tesseract Chinese and English models used for receipt scanning are installed with the app and work offline. Their results can be wrong; check them yourself before saving.

## Backups and uploads

A full backup JSON is plain text and contains cars, expenses, places, notes and vehicle images. Where you keep it and who can see it is up to you. Try to keep at least one backup off the phone, such as on a cloud drive, a computer or removable storage.

With WebDAV and encrypted uploads off, the remote file is plain JSON protected only by HTTPS in transit; with it on, the remote file is AES-256-GCM ciphertext. The encryption password is stored only on this phone, isn't written into backups and can't be recovered. The connection password isn't written into the ledger or the full backup either.

## Open source & license

The app itself is licensed under Apache License 2.0. The third-party components distributed with the APK and their full license texts can be viewed offline under “Me → About → Open-source licenses”; the source code and license are in the [project repository](https://github.com/Selwiro/MileNoteAndroid).
