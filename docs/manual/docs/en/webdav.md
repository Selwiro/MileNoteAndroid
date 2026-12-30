# WebDAV sync

<p class="mn-page-meta">Android 1.1.0</p>

<p class="mn-lede">If you use MileNote on two devices, you can use your own WebDAV storage as a relay. It's not an account and not a cloud service provided by the developer — the files live in storage you control.</p>

Open “Me → WebDAV sync”. Until it's configured, the app works entirely from the local ledger. It works with Nutstore (坚果云), Nextcloud, a Synology NAS or other WebDAV-compatible services.

## First-time setup

1. Create the folder in your WebDAV service first. The app only reads and writes the one JSON file you specify; it won't create folders for you.
2. Under “Connection”, enter the “Server URL” — the full address of the file, for example `https://example.com/milenote/garage.json` — then “Username” and “App password”. The app password is usually generated in the service's own security settings and isn't necessarily your login password.
3. Tap “Save & test”. Only after it succeeds does the “Sync” section below appear.

Release builds only accept HTTPS. If the address is wrong, the password is incorrect, the folder doesn't exist or there's a certificate problem, the test fails; follow the message on the page to fix the address or credentials first.

## Sync now and auto sync

Tapping “Sync now” first compares the phone and the remote:

- Only the phone changed → upload. Only the remote changed → download.
- Both changed → merge record by record. Usually the more recent edit of each record wins, and edits and additions from both sides are kept; deletions are passed to the other side too. If one side deleted a record and the other edited it later, the edited record is kept.
- Only when the same record was edited on both sides at the same time does the app ask you to choose: “Merge (record by record)”, or which side should overwrite which.

With “Auto sync” on, the app only does this while it's open: it syncs once when opened or brought back to the foreground, and again a little while after a local change. Once you leave the app there's no background task and no scheduled sync. Demo mode doesn't sync.

After you delete a record or a car, the app keeps a deletion marker for a while so the other device doesn't bring the deleted data back. These markers are cleaned up after about 180 days.

## The two overwrite buttons

“Upload to remote (overwrite)” and “Download from remote (overwrite local)” don't compare anything; they replace one side with the other, and ask for confirmation again when tapped. They're for when you're sure one side is completely broken and you want to swap the whole file. Don't use them day to day — especially not on a new device's first sync, where “Sync now” is the right choice.

Before downloading over the local data, the app keeps a snapshot on the phone. You can find it as “Roll back to before the last overwrite” in Backup & restore. Uploading over the remote has no such local rollback.

## Encrypted uploads

In the connection settings, turn on “Encrypt uploads (recommended)”, set an encryption password of at least 8 characters and enter it a second time. Once on, the remote JSON becomes AES-256-GCM ciphertext instead of plain text. The encryption password is kept by Android Keystore, only on this phone, and isn't written into backups.

On another device you must enter the same encryption password to decrypt. When setting that device up for the first time, the address, account and app password must also match. There's no way to recover an encryption password; if you forget it, the remote file can no longer be opened. To change the password, it's best to download and decrypt first, set it again, then upload.

Turning encrypted uploads off clears the encryption password stored on this phone; a remote file that's already encrypted only becomes plain text at the next upload. Think about whether other devices still need to read it before turning it off.

Without encryption, the remote file is plain JSON protected in transit only by HTTPS. Make sure the server account itself is secure. With or without encryption, keep a separate [full backup](backup-and-restore.md); sync keeps several devices on the same data, it doesn't keep history for you.

## First sync on a new device

When setting up a new device, use the same address, account and app password; if encryption was on, enter the same encryption password. Choose “Sync now”, not an overwrite button.

Sync has no account system and no real-time push. The two sides only line up when you sync with the app open and online on both devices. Editing the same record on both devices at once can bring up the conflict prompt described above. Get into the habit of syncing before you edit so the two sides don't drift apart.

If the app says the remote is encrypted and this device doesn't have the password yet, enter the encryption password to decrypt. It won't let you upload plain text over the encrypted remote file.
