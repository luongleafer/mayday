# Dashboard implementation notes

- Stageshow Card is vendored under src/shared/stageshow with MIT license and notice. The design uses Mayday colors and Be Vietnam Pro, with shared resource navigation.
- Revised after team feedback: no chart, visit statistics, mock clinical activity or CSV export. Admin has six count cards: patients, medical records, doctors, branches, departments and rooms, followed by resource shortcuts.
- Live counts: patient endpoint total_records, full array lengths for branches/departments/rooms. There is no doctor count endpoint and the paginated record endpoint has no overall total, so those cards show an unavailable state. A failed request never becomes zero.
- Other roles see their permitted resource shortcuts without system-wide counts.
- /overview.html is a development preview with explicitly labeled fixtures; /dashboard uses the real API client and session.
- Figma page 07 Tổng quan: replaced old content inside frame 155:187, preserving that frame id, header/sidebar instances, and editable components. Six statistic instances and five module instances. Figma sample values match the development preview.
- Checked: ESLint, production build, client contract tests and browser layout at desktop/mobile sizes. Live backend responses have not been exercised with an authenticated session.
- No scripted Stage animation exists, so the Stageshow film gate does not apply to this live application screen.
