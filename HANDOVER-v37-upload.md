# Handover: put v37 live

The live theme is named "dauze-theme-v35" but contains older (v34) code. v37 replaces it.

1. Downloads: delete every older `dauze-theme-v3*.zip` (v33 to v36), then download the latest **dauze-theme-v37.zip** again from the chat.
   Use only that file.
2. https://admin.shopify.com/store/dauze-the-brand/themes → if the library is full, remove the oldest
   unpublished drafts (never the live one, never v31 or v28).
3. Add theme → Upload zip file → dauze-theme-v37.zip. When done: ⋯ → Rename → `dauze-theme-v37`.
4. ⋯ → Publish → confirm.
5. VERIFY (all must be true, report each):
   - Open https://www.dauze.shop, right-click → View page source, search `dauze-build`: it must say `content="v37"`.
   - https://www.dauze.shop/collections/chapter-01 shows "COLLECTION 01 / 03" above the title and "NEXT" + "THE LAB" at the bottom.
   - Hovering a menu link makes its letters scramble for a moment.
   If any check fails, stop and report: do not rename or publish anything else.
6. Then run HANDOVER-looks.md Part 0 (undo set discounts, if any) and Parts 2 to 6. Skip its Part 1: this handover replaces it.

Extra check for v37: on the homepage, below the row of pictures there must be no old banners;
an arrow → on the right of the row moves it, and the mouse wheel over the row moves it sideways.
