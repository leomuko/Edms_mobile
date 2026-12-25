# C. feature:workflows

**Work tab root** has segmented tabs **Workflows | Tasks**. The root itself lives in `shared`; this module supplies the Workflows pane, `feature:tasks` the Tasks pane.

**C1 Workflows pane.** Search, scope chips with counts: My action, Sent back, Created by me, Passed through me, Completed, All. Card: title, department and type, current stage "Stage 2 of 4: Finance review", status pill, priority tag, due text, attachment count, owner avatar. My action sorts overdue first. Filter sheet: status, priority, type, department, with an active count and Reset.
**C2 Workflow detail.** Header: title, status pill, priority, type, owner, department, created, due with time left. If it needs you: banner "Your approval is needed" with who is waiting. Description (expandable). **Documents**: AttachmentRows, open preview; to-be-signed ones say "Signature needed" or "Signed". **Progress**: StageTimeline with each stage's state, rule ("Anyone" / "Everyone"), actors with decision, time and comment, SLA. **History**: event list, newest first, first 5 then Show all.
 BottomActionBar only when it's the user's turn. APPROVAL: "Approve" primary, "Reject" secondary, ⋮ with Send back and Delegate. ESIGN: "Review and sign" primary, same others.
**C3 Approve sheet.** What is being approved, optional comment, Approve. Success state, then back to an updated detail.
**C4 Reject sheet.** Reason required here (API makes it optional; we require it: `ASSUMPTION(product)`). Danger button "Reject workflow". States that this ends the workflow.
**C5 Send back sheet.** Choose an earlier stage (radio list with names and actors), comment required. Not offered on stage 1.
**C6 Delegate sheet.** PersonPicker, optional comment. Can't choose yourself.
**C7 Sign document.** Full screen: page of the PDF, place signature by tapping, drag and resize within the page, page switcher. Uses the saved signature; if none, opens C8 first. Toggles: include name, include date. "Sign" asks for biometric or a confirm step, then shows progress and a signed state. Placement is stored as page plus x, y, width, height fractions 0..1. Several documents: a stepper "Document 1 of 2".
**C8 Create signature.** Draw or Upload image, preview, Use once or Save as my signature. Replacing a saved one needs a 6-digit emailed code (demo code 123456), as the API requires.
**C9 Conflict.** One seeded workflow changes while open: acting returns Conflict; show "This workflow was updated by someone else", with Reload.
