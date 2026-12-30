# Settings & other features

<p class="mn-page-meta">Android 1.1.0</p>

<p class="mn-lede">Appearance, language, demo mode and updates all live under “Me”. This page covers the less frequently used parts in one place.</p>

## What's under “Me”

“Me” is arranged in three groups:

- **Vehicles & preferences:** My vehicles, Appearance, Categories & items.
- **Data & sync:** Vehicle report, Data check, Import, Backup & restore, WebDAV sync.
- **App:** About.

At the top of the page there's also a data card showing the number of cars, the number of records and the time of the last backup. If this phone hasn't been backed up for a long time, or WebDAV has an error, the status line says so; tapping the status line opens the WebDAV sync page.

## Appearance and language

Under “Me → Appearance” there are five interface skins: Blue, Forest, Lilac, Amber and Graphite. Light / dark can be “System”, “Light” or “Dark”. The language can be “System”, “中文” or “English”, and changes take effect immediately.

In this version amounts, distance and fuel volume are fixed to CNY / km / L, with no unit switch. The English interface doesn't show renminbi as US dollars either.

## Demo mode

“Me → Try demo mode” loads three virtual cars (petrol, electric, plug-in hybrid) and sample records. Nothing you change in the demo is written to the real ledger, and it's undone when you leave. In demo mode you can't do anything that writes data: importing, exporting a full backup, restoring, deleting cars or data, and WebDAV sync are all unavailable. Exporting ordinary expense CSV and Excel still works, but the files contain demo data.

## Home screen shortcuts

Long-press the app icon to see two shortcuts: “Add entry” and “Scan receipt”. EVs don't offer charging receipt scanning; tapping “Scan receipt” only opens the ordinary “Add entry” and says fuel receipt scanning isn't supported.

## Check for updates

“Me → About → Check for updates” asks GitHub for the latest version. When there's a new one it shows the release notes and a download button; tapping it opens the Release page in the browser. The app never downloads or installs an APK itself; downloading and installing is left to the system browser and file manager.

An APK signed with a different key can't be installed over the existing app. Before changing where you install from, check that the signature matches; if you can't confirm it, back up your data first.

## About, privacy and open-source licenses

“About” shows the app version and a short description, plus the website, GitHub repository, Privacy & data and Open-source licenses.

- **Privacy & data:** explains where data is stored, which permissions the app uses and which services it connects to. The ledger is a single JSON file in the app's private directory; the only permissions are network and approximate location, and location is used for fuel prices today.
- **Open-source licenses:** the app's own license and the full third-party license texts distributed with the APK are here, viewable offline. Android SDK and similar components are linked only.

The app has no accounts, subscriptions, ads or analytics. Checking for updates, fuel prices and WebDAV are its online features: update checks only read version information, fuel prices only download national static data and the adjustment calendar with no province or city information in the request, and WebDAV only connects to the address you enter. If you don't use these features, nothing goes online in the background for accounts or analytics.

## System integration

Sharing a file to MileNote from another app opens the [Import data](import.md) wizard; a full backup JSON is recognized automatically. File selection uses the system file picker. Receipt scanning uses the system photo picker and doesn't request camera permission.

The app is fixed to portrait on phones and has no tablet or landscape two-pane layout. There are no system notifications, no scheduled background sync and no home screen widgets.
