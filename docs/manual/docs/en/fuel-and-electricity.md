# Fuel & electricity

<p class="mn-page-meta">Android 1.1.0</p>

<p class="mn-lede">The second tab is “Fuel” or “Energy”. Petrol cars show fuel economy in liters per 100 km, EVs show electricity use in kWh per 100 km, and plug-in hybrids and EREVs show both. All the numbers come from the fill-up and charging records you enter.</p>

## First, the powertrain

- **Petrol / hybrid:** the second tab is “Fuel”, and the third button at the top right opens “Fuel records”.
- **Plug-in hybrid / EREV:** the second tab is “Energy”. The page shows fuel economy, electricity use and the cost of both.
- **Electric:** the second tab is “Energy”, and the top-right button opens “Energy records”. The page shows electricity use only; there's no fuel price card and no location request.

## Enter fill-ups and charges accurately

When refueling, pick the energy category in “Add entry” (“Fuel” on petrol / hybrid, “Energy” on plug-in hybrid / EREV) and enter fuel amount, unit price and odometer. On a new entry “Filled up this time” is checked by default; uncheck it if you didn't fill the tank. The app can work out the unit price or amount from each other, but the full flag and the odometer must reflect what actually happened.

If you missed a fill-up in between, you can check “Missed earlier” on this one. The app treats it as a new baseline instead of using it to complete the earlier, incomplete span. Missed fill-ups do affect fuel economy, so it's better to log them all.

When refueling a plug-in hybrid or EREV, pick “Charge” from the “Fuel grade” dropdown and the form switches to charge amount, electricity price and “Full charge this time”. EVs only record charging. To make sure intervals can be calculated, enter the odometer whenever you can and set “Filled up this time” or “Full charge this time” correctly.

## Petrol cars: full-tank method

Fuel economy is calculated over complete intervals between two full tanks:

- The first full tank only sets the baseline and won't immediately produce an average.
- Partial fill-ups in between are accumulated and counted together with the next full tank.
- Only an interval that ends with a full tank produces a single fuel-economy figure: the fuel in the interval divided by the distance driven, converted to liters per 100 km.
- Average fuel economy combines the valid intervals in the selected range by distance, rather than averaging each figure directly. Each interval is assigned to the range by its end date.
- Records with a distance difference of 0 or less, no odometer, or a fuel amount of 0 don't produce a valid interval. The next full tank then sets a new baseline.

The overview shows “—” when there's no valid data, and the trend chart says at least two full-tank records with mileage and fuel amount are needed. “Fuel records” at the top right can be filtered by date or keyword. On plug-in hybrids you can also view fuel and charging separately; entries are grouped by month by default.

“Average fuel cost” is fuel spending in the selected range divided by distance, in currency per km. It's not the same as fuel economy per 100 km.

## Plug-in hybrid / EREV: fuel and electricity calculated separately

“Fuel economy” and “Electric economy” on the page are two separate measures, calculated from fill-up records and charging records respectively. Electricity use counts the energy put into the battery, including charging losses, so it may be higher than what the car's display shows.

Both measures divide by the total distance driven, including distance covered on the other energy source. So the fuel figure may be lower than the “fuel economy with a flat battery” you're used to, and electricity use may be diluted. That's how the calculation is defined, not a missing record. The app doesn't combine L/100km and kWh/100km into one number; it only gives “Energy cost per km” as a combined figure.

Without full-tank or full-charge intervals, the plug-in hybrid page estimates from cumulative fuel or charge amount and labels it as a cumulative estimate below the number. The trend chart still only plots full-tank or full-charge intervals. In the records you can filter fuel and charging separately.

## Electric cars: full-charge method

EVs calculate electricity use over charge-to-charge intervals. In “Add entry” the energy category is shown as “Charging”; enter charge amount, electricity price and “Full charge this time”. The first full charge only sets the baseline; partial charges in between are accumulated until the next full charge. Without a full-charge interval, the overview estimates from cumulative charge amount and says so (“cumulative estimate, includes charging loss”). It shows “—” when there isn't enough data. The trend chart only plots complete full-charge intervals, so not every charging entry in the records has its own single figure.

## Fuel prices today

This card only appears in the Chinese interface, and only for cars that can refuel (petrol / hybrid, plug-in hybrid / EREV). The grade on the card comes from the vehicle settings and defaults to 92# when unset; if that grade has no price, it falls back to 92# as well. The app uses the province and city from your location to match national data on the phone. When city-level static data exists it narrows down to the city; otherwise it shows the province price or infers one from cached static differences, and the card notes which basis was used.

The location button on the card re-fetches the city. If location is off, there's no location fix, or the city can't be determined, the last known city is kept, or the default city if there isn't one. Fetching only downloads the public national static fuel-price JSON and the price-adjustment calendar; requests carry no province, city or other parameters. The same city on the same day reuses the on-device cache, a new day fetches again, and the refresh button forces an update.

If a fetch fails, the last usable prices are kept; if prices have never been fetched, built-in reference prices are shown and marked “(reference)”. The price direction comes from third-party forecasts and the next adjustment time is the date in the upstream data; both can change and neither is an official notice. The price at the pump is what counts.

## Easy things to get wrong

- Without checking “Filled up this time” or “Full charge this time”, the entry isn't part of a complete interval; it's still an expense record.
- The unit price on a record only affects that entry's amount and the average unit price in reports; it doesn't feed into fuel economy or electricity use.
- Estimates are labeled in the app. They aren't the result of a complete interval, so don't compare them with full-tank or full-charge figures.
- To look for reversed or missing mileage, open “Me → Data check”.
