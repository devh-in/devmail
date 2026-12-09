# devh Docs parity checklist (Android)

Source: `devh-in/docs` (README, `server/src/*`, `web/src/*`). Reached through the same devh sign-in as Meet, Bearer token against `https://docs.devh.in/api`.

- [x] Sign in with the mail account's devh token, silent refresh (shared `DevhSession`)
- [x] Page list as a tree (nesting by parent, ordered by position)
- [x] Search by title, Starred, Recent, Shared-with-me filters
- [x] Create page, create sub-page
- [x] Open page: title, icon, owner, edited time, word count, breadcrumb path
- [x] Render Markdown: headings, lists, to-dos, quotes, code blocks, tables, rules, bold/italic/strike/highlight/inline code/links
- [x] Edit title and body as Markdown (`PUT /content`), view-only pages hide Edit
- [x] Star / unstar
- [x] Page icon picker
- [x] Share: link access (none/view/edit), invite by email (devh or outside), remove, inherited shares shown
- [x] Version history list
- [x] Comments: read and post
- [x] Trash (30 days): move to trash, restore, delete forever
- [x] Copy as Markdown, open in the web app
- [x] Docs links (`https://docs.devh.in/p/<id>`) open in the app: Android App Links intent filter, also routed from mail
- [x] Entry points in all four designs (Material profile menu, Shell `:d docs`, Deck and Day menus)
- [x] Formatting toolbar (bold, italic, strike, code, link, H1/H2, lists, to-do, quote), slash menu (`/` at line start: headings, lists, to-do, quote, code, divider, table, image, mention)
- [x] Syntax highlighting in code blocks (view and editor) and Markdown highlighting in the editor
- [x] Image upload from the phone (`POST /images`) and pictures shown in pages
- [x] @mentions: people search, `@Name` in the text, mention notification sent on save
- [x] Publish settings: off / web link / passcode, inherit from parent, short address (slug)
- [x] Admin screens for org admins: usage per person, audit log with paging
- [ ] Live co-editing, cursors and avatars (Yjs websocket `/ws/docs/{id}`): needs a Yjs CRDT on Android; the app still polls every 20 s and saves whole-page replacements
- [ ] Restore a version: the server only stores Yjs state per version (no Markdown), so restoring needs the same Yjs support; the list is shown, restore is done on the web
- [x] Editing lock: the app listens to the page's live room (awareness only) and stays read-only while anyone else has it open on the web
