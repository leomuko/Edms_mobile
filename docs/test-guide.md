# Testing the EDMS+ demo build

Everything here runs on invented sample data. Nothing you type leaves the phone, and closing the app completely puts the sample data back to how it started. Only your sign-in, theme, app lock and document list settings are remembered.

## Start it

    scripts/run-demo

This starts the emulator if needed, builds the app, installs it and opens it.

To test on your own Android phone (needed for a real fingerprint, the camera scanner and QR codes), turn on USB debugging, connect it, close the emulator and run the same command. The app is called **EDMS+ Demo**.

## What to type

| Where | Type |
|---|---|
| Sign in | Any email and password. The password `wrong` shows the failed sign-in |
| Workspace | **Northwind Holdings** has the full sample data. **Lakeside Foundation** is there to test switching |
| Join an organization | `507` has a request waiting, `104` you are already in, `611` can be requested |
| Web sign-in setup | `NWH4-7QK2` |
| Changing your saved signature | `123456` |
| A failed upload or message | Put the word `fail` in the file name or message |

**More > Demo controls** changes how the sample data behaves: slow, empty, error or no permission. It also starts a web sign-in request, adds a notification, clears the saved signature and resets the data.

## What to check

Tick each area as you approve it. "Commit" is the change on `feature/app-screens` that goes to `dev` once you approve.

| Done | Area | Try | Commit |
|---|---|---|---|
| [ ] | Sign-in | Sign in, a wrong password, register, reset password, switch workspace, app lock | `0815acf` |
| [ ] | Home | Items needing action, the counters, today's tasks, quick actions, notifications | `5dc7946` |
| [ ] | Documents | Browse, search, open a file, upload, move, share, versions | `62ea304` |
| [ ] | Workflows | Approve, reject, send back, delegate. Sign **Consultancy Agreement** on a page other than the first | `1929cb5` |
| [ ] | Inbox | Memos, letters, circulars. Acknowledge, respond, write a memo and come back to the draft | `ffb96a9` |
| [ ] | Tasks | List, month view, create, edit, duplicate, mark as done | `6568eeb` |
| [ ] | More and settings | Profile, signature, notifications, appearance | `62d5e20` |
| [ ] | Web sign-in | Set up, approve and refuse a request (start one in Demo controls), offline code, backup codes | `9771308` |
| [ ] | Messages | Chat, reply, edit, delete, new group, mute, leave | `140635e` |
| [ ] | Calendar and meetings | Create, edit and delete an event. Reply to a meeting invitation | `e4cbdfd` |
| [ ] | Teams, out of office, recycle bin, assistant | Create a team, delegate your work, restore a file, ask a question | `57f5ff5` |

The shared building blocks (design system, sample data, app shell) are in their own commits before and after these. `git log --oneline` lists them all.

## Good things to try everywhere

- Dark mode, very large text (Android Settings > Display), and turning the phone sideways.
- Demo controls set to **Error**, then Retry. Set it to **Empty** and look at each tab.
- Leave a half-written memo, task or message, then come back to it.
- Sign out in the middle of something, then sign in again. Nothing you had not saved should still be there.

## Known gaps

Not built yet, or waiting on something:

- **Files in chat:** you can open files others sent, but not attach your own.
- **Files from the phone on a memo** are saved in the top Documents folder. The backend team needs to say where they belong.
- **Files over 10 MB** upload, but opening one shows a sample document until the real server is connected.
- **Calendar events** have no way to invite people yet.
- **Some teams have no Open chat button** because no chat is linked to them in the sample data.
- **Dates and months are in English only.**
- **Links to Help, the web app and Change password** are placeholders until the real addresses are known.
- **Downloading to the phone** needs Android 10 or newer.
- **Memo PDFs** show characters outside Western European alphabets as "?".
- **If the phone is in light mode and the app is set to dark,** the opening screen is white for a moment.
- **Turning the phone while typing a memo** can hide the line you are on until you type again.
- **iPhone:** the shared code compiles, but there is no iPhone app to run yet.

Not tested on a real device: fingerprint, the camera scanner, QR codes and TalkBack speech. The emulator does not have them, or cannot run them.
