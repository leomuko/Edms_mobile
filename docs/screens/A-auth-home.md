# A. Sign-in, workspace, Home, notifications

## feature:auth
**A1 Sign in.** Wordmark, "Welcome back", email, password (show/hide), Keep me signed in, Forgot password?, Sign in. Then "or", Continue with Google, Continue with Microsoft, Create account link, terms line. Any valid-looking email and non-empty password works in the demo. A password of `wrong` shows "Email or password is incorrect" above the form. A thin "Demo build" banner says nothing typed is sent anywhere. Google and Microsoft show a short progress state then continue as the demo user.
**A2 Create account.** Full name, email, password with rules shown live (8+ characters, a number, a letter), confirm. Then a "Check your email" screen with Resend (30 s countdown) and Back to sign in.
**A3 Forgot password.** Email, then the same style of confirmation. The wording never reveals whether an account exists.
**A4 Select workspace.** Tabs Organizations, Invitations (count), My requests, Join.
 - Organizations: Create organization card (opens a sheet with name), then cards with name, role, member count, Organization ID. Tap selects, shows progress on that card, opens Home.
 - Invitations: who invited you, role, date; Accept / Decline (confirm decline). Accepting adds the organization.
 - My requests: status pill, message, Cancel request for pending ones.
 - Join: organization ID (digits only), optional message, Send request. Moves to My requests.
 - Sign out in the top bar. When opened from More to switch workspace it has a back button and marks the current one.
**A5 App lock.** If biometric lock is on: wordmark and "Unlock" which calls biometrics on cold start and after 5 minutes in the background. Fallback "Sign in with password".

## feature:home
**A6 Home (tab root).** HomeTopBar with bell and avatar (opens profile). Greeting by time of day with first name, workspace name and date.
 - If a web sign-in request is pending: a prominent card at the top, "Are you trying to sign in?", opens F3.
 - **Needs your action**: up to 5 items across workflows, memos, letters, circulars, ordered overdue first, then soonest due. Each has a type icon, title, from/department, due text (danger when overdue), and what is needed ("Approve", "Sign", "Acknowledge", "Reply"). "See all (n)" opens A7. When empty: "You're all caught up".
 - Counters row: Approvals, Unread memos, Tasks today, Overdue. Each opens the matching filtered list.
 - **Today's tasks**: up to 4 with a check circle that completes in place, with Undo in the snackbar.
 - **Quick actions**: Upload, Scan, New memo, New task.
 - **Recent files**: 5 FileRows, "See all" opens Documents.
 - Pull to refresh. Sections load and fail independently.
**A7 Needs your action (full list).** Filter chips by type with counts, sorted as above, grouped Overdue / Today / Later.
**A8 Notifications.** Tabs All / Unread (n). Grouped Today / Yesterday / Earlier. Kind icon, title, body (2 lines), time, unread dot. Tap marks read and opens the target. Swipe toggles read. Mark all read in the top bar, disabled when none unread.
