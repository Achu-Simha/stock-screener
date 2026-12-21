# Streener

An Android app that ranks liquid NSE names and shows an entry, an exit, a stop, and the risk as a percentage of the entry.

A suggestion can still lose money. The risk percentage is the planned loss if the stop fills, and a gap can lose more. The list stays filled with the best available names. When the market is closed, the figures use the previous close.

## What it checks

You pick a window from 1 day to 1 year. Each idea shows an entry, an exit, a stop, a risk percentage, an expected return, and how long that exit would take if price covers a fraction of its average daily range. That period is a pace estimate.

Longs are allowed only while Nifty is above its 50-day and 200-day averages and the last five sessions are not a sharp drop. Names under ₹50, names with thin volume, and candles that have already run are skipped.

Presets follow the public filter families on screens such as Groww's intraday list and all-stock screener (day change, RSI, MACD, 52-week location, volume). Prices come from Yahoo Finance's public chart endpoint for NSE symbols. The app is not affiliated with Groww and it does not place orders.

## Run

Open the project in Android Studio and run the `app` configuration on a device or emulator. The first launch asks you to acknowledge the loss warning before any scan starts.

Default loss budget is 0.5% of a ₹1,00,000 book, and no single idea uses more than 20% of capital. RSI bounces use half of that budget.
