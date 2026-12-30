# Import data

<p class="mn-page-meta">Android 1.1.0</p>

<p class="mn-lede">If you've kept records in another expense app, or exported an expense CSV from MileNote, you can bring them in here. Files are parsed on the phone and never uploaded.</p>

The entry is “Me → Import”. Don't use this to restore a full backup from a file; go straight to “Restore from JSON backup” in [Backup & restore](backup-and-restore.md). If a full backup is shared to MileNote from the system share sheet, the app recognizes it by itself.

## What can be imported

- **MileNote CSV:** export the expense CSV from Backup & restore first, edit it, then import it back.
- **Bear (小熊油耗):** XLS or XLSX, both fuel records and expense records. Not offered for EVs.
- **Qianji (钱迹):** XLSX or JSON.

Spreadsheet files are limited to 10 MB and 20,000 rows; full backups to 32 MB. Anything larger is rejected. You can also select a file in a file manager or another app and share it to MileNote through the system share sheet; the app opens the import wizard directly.

## Import step by step

1. Tap “Import”, pick the source, then the file. If the system picker doesn't show your file, check the format: Bear accepts only XLS / XLSX, Qianji XLSX / JSON.
2. If the workbook has several worksheets, pick one under “Worksheet”. If you don't want the current one, tap “Skip this worksheet”; after a sheet is imported you can tap “Continue with next” or “Finish”.
3. Check the recognized records under “Preview”. You can adjust the field mapping, tap a row to correct it, or untick rows you don't want. An empty field mapping means that column isn't imported.
4. If needed, set the options under “Import options”: which category unrecognized ones are grouped into, and which side wins when fuel costs come from both Bear and Qianji.
5. Pick “Target vehicle”, then start the import. It doesn't have to go into the current car; the result page has “View vehicle”.

The last column of a MileNote CSV is “记录编号” (record ID). Importing the same ID again updates the existing record in place instead of adding a new one. For other sources, when a duplicate is found you're asked whether to “Overwrite” the original or “Ignore duplicates”.

## After an import

At the end of each import, the result page has “Undo last step”. It only undoes the worksheet that just finished, and only inside the wizard; once you leave, later imports or manual edits aren't rolled back with it. So if you spot a mistake, undo it on the spot.

Service records can be imported without an odometer: they're recorded as an expense only and won't automatically complete service to-dos. Qianji service records that carry an odometer and match an item's to-do do complete the matching reminder automatically. Bear's “Expense records” sheet is treated as ordinary spending and won't complete services.

If a record has an empty or unrecognized category, it shows as “Uncategorized” or is grouped per the import options; you can change the category later in Expense details. After an import finishes or a backup is restored, the app runs [Data check](health.md) automatically and lets you know if anything came up.

## Common questions

- **I only want to add a few records without piling up duplicates:** untick rows in Preview and use “Ignore duplicates”, or tap “Undo last step” right after importing.
- **Can a file with only headers be imported?** No. With no rows to import, the app asks you to check the date and amount field mappings.
- **Importing Bear data into an EV?** That source can't be selected for an EV; pick another source or a full backup.
