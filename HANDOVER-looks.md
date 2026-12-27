# Handover: Looks (Becane model) — replaces HANDOVER-shop-ops.md and HANDOVER-sets.md

Do NOT run HANDOVER-shop-ops.md or HANDOVER-sets.md. If parts of them were already done, Part 0 undoes them.
Store admin: https://admin.shopify.com/store/dauze-the-brand. Report after each part.

## Part 0 — Undo the discount route (only what exists)
1. Discounts: delete every discount whose title starts with "Set " (the Buy X get Y set discounts).
2. Products: for any product where "Set partner" or "Set offer" is filled, clear both. Save.
3. If templates named look-01, look-02, look-03 were created: on each product using one, set Theme template back to the default, Save.
4. Report what you removed (or "nothing to undo").

## Part 1 — Theme v36
Run HANDOVER-v34.md but with the file **dauze-theme-v36.zip** and the name **dauze-theme-v36**
(if v33, v34 or v35 are in the library and not live, remove them first). Publish v36. Report the Current theme name.

## Part 2 — The "Look" content type (once)
Settings → Custom data → Metaobject definitions → Add definition.
- Name `Look`, type (API handle) exactly `look`.
- Fields, keys EXACTLY as written:
  | Name | Key | Type |
  |---|---|---|
  | Title | `title` | Single line text (one value) — set as display name |
  | Image | `image` | File (images only) |
  | Video | `video` | File (videos only), optional |
  | Model height | `model_height` | Single line text |
  | Sizes worn | `sizes_worn` | Single line text, **list of values** |
  | Products | `products` | Product, **list of products** |
- Options: Storefronts access ON. **Web pages ON**, URL handle `look`, template `look`.
  (If "Publishable"/Active status is offered, turn it on and set each entry to Active.)
- Save. Report the definition's type and the six keys.

## Part 3 — Product field (once)
Settings → Custom data → Products → Add definition: Name `Look`, key exactly `custom.look`,
type Metaobject → reference **Look** (one). Save.

## Part 4 — The three looks
Content → Metaobjects → Look → Add entry, three times. Leave Model height and Sizes worn EMPTY (the owner fills them).
| Title | Image (Files) | Products (in this order) |
|---|---|---|
| The Field | DAUZE-PRODUCT-287.jpg | RFM-01 Technical Jacket, Military Green · RFM-02 Technical Trousers, Military Green |
| The Patchwork | DAUZE-PRODUCT-88.jpg | LA-42 Upcycled Patchwork Sweatshirt (Limited) · SW-03 Upcycled Wide Sweatpants, Sand (Limited) |
| The Cloud | dauze-theme-product_3.jpg (DN-03's first photo) | DN-03 Cloud Print Denim Overshirt · DN-02 Wide-Leg Cloud Print Jeans, Sky Blue |
Then on each of those six products: Metafields → Look = its look. Save.
CHECK: open each look's web page (the entry shows "View" / its URL, /pages/look/<handle>). Report the three URLs.

## Part 5 — Looks page in the menu
1. Online Store → Pages → Add page: title `Looks`, Theme template `page.looks` (shown as "looks"). Save.
2. Navigation → Main menu → add item `Looks` → that page, placed after Chapter 02 (before Gallery). Save.
CHECK: https://www.dauze.shop/pages/looks shows 03 LOOKS with the three photos.

## Part 6 — Winter Set text
Run HANDOVER-deposit-text.md if not done yet.

## Stop and report instead of guessing if
a key or type cannot be set exactly as written, a file or product is not found, or "Web pages" is not offered.
