# Vehicle report

<p class="mn-page-meta">Android 1.1.0</p>

<p class="mn-lede">Month covers one calendar month, Year one calendar year, and All time runs from your first record to today. Open “Me → Vehicle report”.</p>

## Choose a period

There are three tabs at the top: “Month”, “Year” and “All time”. Tap the arrows beside the period to move back or forward; tap the date in the middle to pick a month or year. You can't move into the future. The current month or year, before it's over, is marked “In progress” and its numbers only go up to today. Switching cars returns the report to this month.

In Month and Year, distance, cost per km and daily average are calculated for that period. In All time the third number is “Monthly”: total spending divided by the calendar months from the month of the first record to this month, including months with no records. The page states the number of months and how many of them had records.

## Cards, from top to bottom

1. **Cover:** spending for the period, distance, cost per km and daily average (monthly average for All time).
2. **Comparison:** Month can switch between “MoM” and “YoY”; Year only compares with the previous year; All time has no comparison. Only items with data in both periods are shown. For a month that isn't over, the comparison is with the same point last month or the same month last year.
3. **Breakdown:** a donut chart with category shares and amounts. Up to four categories are listed, the rest are grouped as “Other N”. Tapping a category opens Expense details filtered to that period and category.
4. **Fuel economy / electricity use:** shown only when the period has matching records. Full-tank / full-charge intervals take priority; when there are none it's marked “est.”. The card also shows average unit price, number of entries, fuel or charge amount, and number of intervals.
5. **Trend:** only in Year and All time. Year is drawn by month; All time is drawn by year or the last 12 months. Tapping a bar jumps to that month or year.
6. **Highlights:** the largest single expense and the priciest fill-up or charge.

## Share

When the period has records, a share button appears at the top right. The share page has three actions:

- **Save image:** generates a 1080×1440 PNG.
- **Share image:** hands the image to the system share sheet.
- **Share text:** sends the report as text. If the image can't be generated, it falls back to sharing text.

The share image uses a fixed dark layout and contains the period, car name, spending and comparison, distance / cost per km / daily or monthly average, top four categories, energy use, date range and number of records. The text version also includes each category's amount and share. Take a look before sending in case it contains a car name or amount you'd rather not share.

## Calculation boundaries

- The report only covers the current car. To see another car, switch cars first.
- Only expenses counted as costs are included. Records marked “Not counted as expense” still show in the details and their amounts, but not in spending, cost per km or the breakdown; fill-up count and fuel volume are still counted.
- Future-dated records count only in All time, not in Month or Year. The shared text says whether any such records exist.
- The report is empty only when the period has no records. A period with records but 0 spending still shows a report.
- Changing a record's date moves it to another period; be careful with the report's date range when backfilling old data.
- Depreciation, loan interest, unrecorded income and the like never appear in the report.

Month has no trend card; use Year to see month-by-month changes. With no records, the page shows only the empty state and “Add entry”.

To change the filter range or see every record, go to Expense details under [Cars & expenses](cars-and-expenses.md); for how energy use is calculated, see [Fuel & electricity](fuel-and-electricity.md).
