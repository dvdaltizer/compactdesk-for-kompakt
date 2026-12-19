# CompactDesk privacy policy

*CompactDesk, a desk display for the Mudita Kompakt, by Slow Pixels (David Altizer). Effective December 9, 2026. On the phone it's labelled "Desk".*

## The short version

- CompactDesk has no accounts, ads, analytics or tracking, and there's no CompactDesk server. Nobody at Slow Pixels
  sees anything you set in it.
- What it shows (your calendars, your photos, your settings) stays on your phone.
- It goes online for two things only: the weather for your town, and looking a town up when you choose one. Both go to
  Open-Meteo, and neither sends anything about you.

## What stays on your phone

- **Your settings:** which screens are on, which way the desk stands, how often the screens change, your town, the
  world clock's cities, the countdown's name and date, the photo folder, the Bible translation, your working hours,
  and which calendars show.
- **The last weather forecast** for your town, so the desk can show it without a connection.

All of it is kept in the app's private storage. CompactDesk turns off Android's cloud backup. Uninstalling it deletes
all of it.

## Your calendars

If you allow it, CompactDesk reads the calendars on your phone (CompactCalendar's, DAVx⁵'s, Mudita's) to show what's
next: each event's title, time and place. It only reads them. It never changes, copies or sends an event. In
Settings › Calendars you can leave any calendar off the desk. Without the permission, the calendar screens say so and
the rest of the app works as usual.

## Your photos

If you allow it, the Photo screen shows one photo at a time from the folder you choose (or from all your photos),
turned into black and white dots for the E Ink screen. The photos are read on the phone and never copied off it or
sent anywhere.

## The weather

- When you've chosen a town and the Weather or Glance screen is on, CompactDesk asks Open-Meteo (api.open-meteo.com)
  for the forecast, at most every half hour while the desk is showing.
- The request carries only the town's position (latitude and longitude, to four decimal places), the temperature unit
  and the time zone. It contains no name, account or identifier. Like any connection, the server sees the internet
  address it came from.
- When you look a town up in Settings › Town, the name you type is sent to Open-Meteo's place search
  (geocoding-api.open-meteo.com), with the phone's language, to find matching towns.
- Open-Meteo is a free, open weather service, and its data is under the CC BY 4.0 licence. Its own terms and privacy
  policy are at open-meteo.com.
- Nothing else in the app uses the internet. Without a town, CompactDesk never goes online.

## The Moon and the verse

The moon's phase and the sun's times are worked out on the phone. The verse of the day comes from Bibles stored in the
app. Nothing is fetched.

## What CompactDesk asks Android for

| Permission | What it's for |
|---|---|
| Read calendars | Showing your events on Glance, Up next, Today, Work day, Week and Month (asked when you first open one) |
| Read photos | The Photo screen (asked when you first set it up) |
| Internet, network state | Only the weather and the town search |

CompactDesk also keeps the screen on while the desk is in front, always or only while charging (Settings › Screen
stays on). That needs no permission.

## Slow Pixels for Mac

If you use Slow Pixels for Mac, it can read and change CompactDesk's settings over the USB cable, and set the screen's
light while the phone charges. That goes straight from your Mac to the phone through Android's developer connection,
which only a computer you've allowed can use. Nothing goes over the internet.

## Buy me a coffee

About › Buy me a coffee shows a web address, slowpixels.com/coffee, and a code to scan with another phone. Nothing on
that screen opens a web page. The address leads to Slow Pixels' tip page. CompactDesk itself sends nothing and never
learns whether you gave a tip. If you do, the service that runs the tip page handles the payment under its own privacy
policy.

## Your rights

Slow Pixels holds no data about you: CompactDesk sends nothing to Slow Pixels. This applies wherever you live,
including under the EU General Data Protection Regulation and California's privacy laws. Nothing is sold or shared
for advertising.

CompactDesk isn't directed at children and collects nothing that identifies anyone.

## Changes and contact

If this changes, the new version will be posted here with a new date, and the app's changelog will say so.

Questions: Slow Pixels, David Altizer, david@slowpixels.com
