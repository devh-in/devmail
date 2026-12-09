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
- [x] Docs route accepts a `docs.devh.in/p/<id>` link (no Android intent filter or mail-link hook yet)
- [x] Entry points in all four designs (Material profile menu, Shell `:d docs`, Deck and Day menus)
- [ ] Live co-editing, cursors and avatars (Yjs websocket `/ws/docs/{id}`): the app polls every 20 s and saves whole-page replacements
- [ ] Slash menu, bubble toolbar, smooth caret, syntax highlighting, image paste/upload
- [ ] Restore a version, slug and publish/passcode settings, @mentions, org admin stats and audit log
