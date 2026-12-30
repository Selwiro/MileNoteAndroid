# Receipt scanning

<p class="mn-page-meta">Android 1.1.0</p>

<p class="mn-lede">The app can read the numbers on a fuel receipt or a pump display first, then fill the result into the Add entry form. Anything it gets wrong can still be changed.</p>

## Where to find it

- In “Add entry”, pick an energy category (called “Fuel” on petrol cars, “Energy” on plug-in hybrids and EREVs) and tap the receipt icon next to the amount field. Its accessibility name is “Scan receipt”.
- You can also long-press the app icon on the home screen and choose “Scan receipt”. EVs still have this shortcut, but it only opens the ordinary “Add entry” and says fuel receipt scanning isn't supported.

The app uses the system photo picker and only picks a photo that already exists; it doesn't request camera or storage permission.

## How scanning works

1. Pick a photo of a receipt or a pump display. It can be a printed receipt or a photo of an LED / LCD screen.
2. The app recognizes it on the phone. Printed receipts and screen text go through Tesseract's Chinese and English models, looking for the amount paid, fuel amount, unit price, amount due, discount, date and odometer. For seven-segment pump displays, the app also reads the amount, liters and unit price directly by digit position, then checks whether amount ≈ liters × unit price.
3. Check the result. Tap “Use result” to fill the recognized content into the form, or tap “Fill in / edit the readings”. If the text was misread, edit “Raw text (edit and re-parse)” and tap “Re-parse”.

Recognition only fills fields that are still empty and never overwrites what you've already entered. The same applies to the date: once you've changed it by hand it won't be overwritten. You still need to check everything yourself before saving.

## How accurate is it

Curled or glossy receipts, photos that cut off half the paper, faded print, or receipt layouts far from the usual ones can all fail or be misread. Pump displays only help when the seven-segment digits are clear. The app does its best to find clues in the text and in the arithmetic, but it won't confirm whether the entry is correct for you.

If recognition fails, just type into the form by hand; recording expenses still works. Receipt scanning and the “fuel amount × unit price” calculation in the form aren't the same thing: scanning just saves you some typing.

## Photos and privacy

Recognition happens entirely on the device. The selected photo is used only in memory for recognition — it's never uploaded, never stored in the ledger and never kept for next time. The saved ledger only contains the fields you checked and filled in. It works offline.

## Not supported

- EVs can't scan charging receipts and don't have this entry.
- There's no battery health analysis, range estimate, or automatic recognition of the vehicle or station name from a photo.
- When a receipt's discount, amount due and amount paid don't agree, recognition may not be able to decide for you; check before saving.
