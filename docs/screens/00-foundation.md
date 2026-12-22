# 00 Foundation

Look: follow `../docs/research/legacy-mobile-ui/sheets/s01.jpg` and `s04.jpg` (white cards on a very light blue-grey background, 1dp borders instead of shadows, 12dp radius, blue primary, small uppercase section labels, tinted square icon tiles, bottom sheets with grabber and close button). Calm, dense enough for work, no gradients except folder tiles.

## Tokens
- Primary `#2563EB`, brand navy `#080F20`, dark foreground `#EAF0FF`. Light background `#F5F8FE`, surface `#FFFFFF`, border `#E2E8F0`, text `#0B1220`, muted `#5B6779`. Dark background `#080F20`, surface `#111A2E`, raised `#182338`, border `#24314B`, muted `#9AA8C0`, primary `#5B8DEF`.
- Semantic pairs (container / content) for info, success, warning, danger, neutral in both themes. Text contrast at least 4.5:1.
- Fonts: Outfit (600, 700) for display and titles, Inter (400, 500, 600) for the rest. Bundled, with OFL licence files. Styles: display 28, title 22, heading 18, subheading 16, body 15, bodySmall 13, label 12, overline 11 uppercase with 0.8 tracking.
- Spacing 4, 8, 12, 16, 24, 32. Radius 8 small, 12 card and button, 16 sheet tile, 24 sheet.
- Icons: Lucide outline set (ISC licence) as Compose vector resources, about 90 covering every spec here, exposed as `EdmsIcons.X`. File-type icons: tinted page tile per kind (PDF red, Word blue, Excel green, PowerPoint orange, image violet, archive amber, other grey).
- EDMS+ wordmark as a composable: Outfit bold "EDMS" in navy (or foreground in dark) and a blue plus.

## Components (each with light and dark previews)
EdmsButton (primary, secondary, danger, text; loading; leading icon), EdmsIconButton, EdmsTextField (label above, helper, error, leading/trailing, password), EdmsTextArea with counter, EdmsSearchField, EdmsCheckbox, EdmsSwitchRow, SegmentedTabs, FilterChipRow, EdmsScaffold, EdmsTopBar (title, back, actions), HomeTopBar (wordmark, bell with badge, avatar), BottomActionBar, EdmsBottomSheet, ConfirmDialog, EdmsCard, ListRow, SectionHeader, StatusPill, PriorityTag, CountBadge, Avatar and AvatarStack, FileIcon, FolderTile, FileRow, AttachmentRow, PersonRow, PersonPicker (searchable multi or single select sheet content), StageTimeline, ProgressBar, Skeletons (row, card, detail), EmptyState, ErrorState, NoPermissionState, StateHost(LoadState), InfoBanner, DateTimeField with picker, SnackbarHost, SignaturePad (draw, clear, export strokes), PullToRefresh wrapper.

## Shell
- Edge to edge, themed splash with the plus mark, adaptive launcher icon (blue plus on white) with monochrome layer.
- Tabs and navigation as in `docs/architecture.md`. Inbox and Home tabs show unread badges.
- Every key has an entry from day one: features not built yet show a plain placeholder screen with its name, so the graph is complete.
- `scripts/gw`, `scripts/run-demo`, `scripts/emulator`, `scripts/ui`, `scripts/shot` as used in CLAUDE.md and the QA skill.
