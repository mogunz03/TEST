# Handover: upload and publish dauze-theme-v34

What v34 changes: prices show their currency code for visitors outside the eurozone
("$2,487 TWD"), and the cart can show a "Complete the set" offer. v34 includes everything in v33:
if v33 was not uploaded yet, upload v34 instead; if v33 is already in the library, remove v33 and upload v34.

## 1. Free a slot (the library holds max 20 themes)
1. Open https://admin.shopify.com/store/dauze-the-brand/themes
2. In the Theme library, list every theme name with its "last saved" date.
3. NEVER delete: dauze-theme-v32 (live), v31 (id 201523659085), v28 (id 201286222157).
4. Delete the TWO OLDEST other drafts (⋯ → Remove). If unsure about one, skip it and pick the next oldest.
   Report which two you deleted.

## 2. Check the live theme for editor work before replacing it
1. On dauze-theme-v32 → Customize → page menu → Products.
2. If any template other than "Default product" and "becane" exists (e.g. look-01),
   STOP before step 4 and report its name: it must be copied into v33 first.

## 3. Upload
1. Theme library → Add theme → Upload zip file → `dauze-theme-v34.zip` (from Downloads).
2. When it finishes, ⋯ → Rename → `dauze-theme-v34`.

## 4. Preview, then publish
1. ⋯ → Preview. Check: homepage video cover plays, header shows CHAPTER 02 SOON,
   /products/winter-bundle shows €69 (with your normal location), cart page loads.
2. If all OK: ⋯ → Publish → confirm. v32 stays in the library as the backup.
3. Report: the "Current theme" name, and the theme id from its Customize URL.
   Do not run cart or checkout tests in this browser (its VPN/ad blocker distorts them).
