# DAUZE: publish v31 + Chapter 01 + gallery (one run)

For the Claude Chrome extension, in the Shopify admin of **dauze-the-brand**
(admin.shopify.com/store/dauze-the-brand). Do the parts **in order**. Each step has a CHECK:
if a check fails, stop and report exactly what you see. Do NOT carry on past a failed check,
and do NOT report a step as done unless its check passed.

**Theme IDs (use these exact links, never type or guess a theme URL):**
- dauze-theme-v31 = ID `201523659085`
  - editor: https://admin.shopify.com/store/dauze-the-brand/themes/201523659085/editor
- dauze-theme-v28 (current live) = ID `201286222157`
- theme list: https://admin.shopify.com/store/dauze-the-brand/themes

If any page says "The specified theme does not exist", you used a wrong link: go back to the
theme list link above and use the buttons there.

Do NOT touch: product names, prices, descriptions, The Lab collection, pages, or any theme
other than the ones named here. Do NOT upload, delete or duplicate any theme.

---

## PART A: Publish v31

1. Open https://admin.shopify.com/store/dauze-the-brand/themes
2. Scroll to the **Theme library** list and find the row named **dauze-theme-v31**.
   (The "Current theme" card at the top is dauze-theme-v28.)
3. On the v31 row: **⋯ → Publish** → confirm Publish. Do not open the editor for this step.

CHECK: the top "Current theme" card now says **dauze-theme-v31**. Open https://www.dauze.shop/pages/about-us:
there is NO large centred paragraph above the footer bars ("DAUZE comes from dose…"), and the title
"ABOUT US" sits on the left with a thin line under it.

---

## PART B: Chapter 01 collection

### B1. Create the collection
1. Products → Collections → **Create collection**.
2. Title `Chapter 01`. Description empty. Type **Manual**.
3. Search engine listing → Edit:
   - Page title `Chapter 01 | DAUZE`
   - Meta description `DAUZE Chapter 01: the full current collection. Small runs of trousers, denim, outerwear and knitwear, made to be worn often and kept.`
   - URL handle `chapter-01`
4. Sales channels: **Online Store** ticked. Save.

CHECK: https://www.dauze.shop/collections/chapter-01 loads (0 items is fine for now).

### B2. Add every product (The Lab pieces included)
1. Products list, view **All**, no filters.
2. Tick the header checkbox. If offered, click "Select all … products".
3. **⋯ More actions → Add to collection(s) → Chapter 01** → Save.

CHECK: /collections/chapter-01 shows **23 items**, same as /collections/all, including DP-05 Velvet
Cargo Trousers, AP-12 Canvas Trousers and the Winter Set. /collections/the-lab still shows **10**.

### B3. Menu
1. Online Store → **Navigation → Main menu**.
2. Item **Chapter 01** → link → **Collections → Chapter 01**. Keep the name `Chapter 01`.
3. Delete the items **Genesis Capsule** and **Must Have** (with any sub-items).
4. Save. Open the **Footer** menu: if either appears there, delete it and save.

CHECK: on https://www.dauze.shop the header reads `CHAPTER 01 23` and `THE LAB 10`; CHAPTER 01 opens
/collections/chapter-01; MENU no longer lists Genesis Capsule or Must Have.

### B4. Delete the old collections
Products → Collections → **Must Have** → Delete collection. Then **Genesis Capsule** → Delete.
(Only the collections are deleted; products stay.)

CHECK: Collections lists Chapter 01 and The Lab; Products → All still shows 23 products.

### B5. Redirects
Online Store → Navigation → **URL Redirects** → Create, twice:

| From | To |
|---|---|
| `/collections/must-have` | `/collections/chapter-01` |
| `/collections/genesis-capsule` | `/collections/chapter-01` |

CHECK: both old addresses land on Chapter 01.

---

## PART C: Gallery photos

The Gallery page expects 17 photos that are not in Shopify yet:
`DAUZE1126-2.jpg, DAUZE1126-4.jpg, DAUZE1159-2.jpg, DAUZE1260-4.jpg, DAUZE1340.jpg, DAUZE1340-7.jpg,
DAUZE1546.jpg, DAUZE1546-1.jpg, DAUZE1595.jpg, DAUZE1595-2.jpg, DAUZE1595-3.jpg, DAUZE2775.jpg,
DAUZE2775--9.jpg, DAUZE2775-1.jpg, DAUZE2775-3-1.jpg, Untitled-1.jpg, IMG_0858.jpg`

### C1. Try to upload them
Content → **Files → Upload files**. The files are on the Mac in `~/Desktop/DAUZE-shopify/insta`
(16 files) and `~/Desktop/DAUZE-shopify/gallery/IMG_0858.jpg`. Keep the names exactly.

- If you **can** select local files: upload all 17, then go to CHECK C.
- If you **cannot** open local files from the browser: do NOT improvise. Go to C2.

### C2. Only if C1 was impossible: hide the empty Instagram block
1. Open https://admin.shopify.com/store/dauze-the-brand/themes/201523659085/editor
2. Top page selector → Pages → **gallery**.
3. In the left sidebar, find the section headed **INSTAGRAM** → click the **eye icon** to hide it.
4. **Save**.

CHECK C: open https://www.dauze.shop/pages/gallery.
- After C1: the INSTAGRAM section shows its photos (no empty area under the heading).
- After C2: there is no "INSTAGRAM" heading at all; the GALLERY photos show.

---

## Report back
- A: live theme name
- B: items on /collections/chapter-01 and /collections/the-lab; menu items in order; both redirects yes/no
- C: did you do C1 (uploaded) or C2 (hid section)?
- Anything that did not match these steps
