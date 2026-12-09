# Test A1 on the Pixel: the sheet

Throwaway trial code; none of it is the app. Your part is to press the buttons and say, for each run, **whether you heard the beep**. After each part you press **Copy log** in the app and paste the log to Claude (no cable is used: the app is installed from its GitHub page). About fourteen runs of two to three minutes each.

## Before the first run

1. On the Pixel, open https://github.com/HKBar1sta/a1-alarm-test/releases in the browser, download `a1-alarm.apk` and open it; allow the browser to install apps when the phone asks ("A1 alarm test" appears). With no cable, Android's audio rule cannot be checked or reset from the computer: it is at the phone's own setting unless a test command was ever run on this phone, which the log cannot show.
2. Open it. Press **Ask for notifications** and allow.
3. Press **Open exact-timing settings** and switch "Allow setting alarms and reminders" **on**. Go back.
4. Set the phone's **alarm volume** to about half (Settings › Sound). Leave it there for the whole test.
5. Ringer on normal, Do Not Disturb off, no headphones or Bluetooth speaker connected.

## How one run goes

1. Under "What I will do before it fires", choose the line the table names.
2. Leave the delay at 2 minutes (5 minutes where the table says so).
3. Press the scenario's button. One run at a time: the app refuses a second.
4. Do what the plan says, at once:
   - **home-locked:** press Home, then lock the phone.
   - **home-unlocked:** press Home and leave the screen on the home screen, awake.
   - **swiped-locked:** open the recent apps, swipe the test app away, lock the phone. (Not Settings › Force stop: that cancels the alarm.)
   - **open-unlocked:** leave the app on the screen and keep the screen awake.
5. Wait for the due time (the app shows it), plus a minute. Listen.
6. Write down: heard or not; roughly how late. To stop the beep: "Stop" on the notification, or open the app and press **Stop sound**. Wait until it has stopped before the next run.

## Part 1: exact timing allowed

| Run | Scenario | Plan | Phone state | What is expected (from Android's documentation, not tried) | Heard? |
|---|---|---|---|---|---|
| 1 | S1 | home-locked | normal | Beep: this is the design's route | |
| 2 | S2 | home-locked | normal | Beep: the same with the other kind of service | |
| 3 | S3 | home-locked | normal | Silence: no service, a control | |
| 4 | S4 | home-locked | normal | Not known: the sound played as media, a control | |
| 5 | S1 | swiped-locked | normal | Beep | |
| 6 | S1 | home-unlocked | normal | Beep | |
| 7 | S1 | open-unlocked | normal | Beep: the app is on screen, a control | |
| 8 | S1 | home-locked | ringer on **silent** | Not known: no page read says | |
| 9 | S1 | home-locked | **Do Not Disturb** on, as you normally have it set | Depends on whether your Do Not Disturb lets alarms through | |

If S1 is silent in run 1 and S2 beeps in run 2, use S2 for runs 5 to 9.

After run 9: ringer back to normal, Do Not Disturb off. Press **Copy log** and paste it to Claude.

## Part 2: exact timing refused

Open the app, press **Open exact-timing settings**, switch it **off**, go back. (Android may close the app when you do; open it again.) Then press **Cancel pending alarms** once, so that nothing left over blocks the next run.

| Run | Scenario | Plan | Delay | What is expected | Heard? |
|---|---|---|---|---|---|
| 10 | S1 | home-locked | 2 | "NOT scheduled" at once; nothing to listen for | |
| 11 | S5 | home-locked | 5 | Not known. May also be late: wait fifteen minutes past the due time before giving up | |
| 12 | S6 | home-locked | 5 | The phone's own alarm sound, from a notification; may be late | |
| 13 | S6b | home-locked | 5 | The phone's own notification sound; may be late | |
| 14 | S6 | home-locked | 5 | With **Do Not Disturb** on: depends on your settings | |

Leave a few minutes between runs 12, 13 and 14: Android may quieten notifications that follow each other closely.

## What this test does not show

- Nothing about stock Android: this is GrapheneOS.
- Nothing about the permission a calendar app may be given automatically by Google Play (`USE_EXACT_ALARM`): the test app uses the one you switch by hand, so that both states can be tried.
- Nothing about the whole screen on a locked phone (test A3), restarts or dozing overnight (test A2).
- The app is installed from a file, not from a store.
