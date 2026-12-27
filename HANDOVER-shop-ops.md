# Handover: shop management run (sets, discounts, looks)

Run the parts IN ORDER. Report after each part. Never delete products, files or themes except where a step says so.
Store admin: https://admin.shopify.com/store/dauze-the-brand

## Part 0 — Theme first
Run HANDOVER-v34.md completely (upload + publish dauze-theme-v34). The looks in Part 4 are built
in the v34 editor: if they were built in v32 they would be lost when v34 is published.
Do not start Part 4 until the Current theme is dauze-theme-v34.

## Part 1 — Product fields (once)
Settings → Custom data → Products → Add definition:
- `Set partner`, key exactly `custom.set_partner`, type Product (one product)
- `Set offer`, key exactly `custom.set_offer`, type Single line text (one value)

## Part 2 — Set pairs (fill both products of each pair)
For each row: open product A → Metafields: Set partner = B, Set offer = `20% off`. Save.
Then open B → Set partner = A, Set offer = `20% off`. Save.

| Pair | A | B | Live today? |
|---|---|---|---|
| 1 | RFM-01 Technical Jacket, Military Green | RFM-02 Technical Trousers, Military Green | yes |
| 2 | DN-03 Cloud Print Denim Overshirt | DN-02 Wide-Leg Cloud Print Jeans, Sky Blue | waits for DN-02 restock |
| 3 | LA-42 Upcycled Patchwork Sweatshirt (Limited) | SW-03 Upcycled Wide Sweatpants, Sand (Limited) | waits for SW-03 restock |
| 4 | DN-04 Two-Tone Denim Overshirt, Puffed Pockets, Rust | DN-01 Two-Tone Patched Denim Trousers, Rust | waits for DN-04 restock |

Do NOT pair SW-01/SW-02: they are already sold together as SET-01.

## Part 3 — Automatic discounts (two per pair)
Discounts → Create discount → Buy X get Y → Automatic discount. For each pair, create BOTH directions:
- Title `Set <A code> + <B code>` · Customer buys: minimum quantity 1, specific product A
  · Customer gets: quantity 1, specific product B, Percentage 20 · Max uses per order: 1
  · Combinations: Product discounts UNCHECKED · Start now, no end date.
- Then `Set <B code> + <A code>`: buys B, gets A, same settings.
8 discounts in total. Report any shown as not active or with a warning.

## Part 4 — Shop the look templates (in the v34 editor)
For each look: Online Store → Themes → dauze-theme-v34 → Customize → page menu Products →
Create template (name below, based on Default product) → Add section "Shop the look" below the product section →
Photo = the file below (Content → Files, search the name) → Shape "Same as photo" → add the Product tags below
(Add block → Product tag; set Product, Left↔right, Top↕bottom) → Save.
Then look at the preview: each dot must sit on its garment; nudge the sliders by a few % if not.

| Template | Photo file | Tag 1 (product · L↔R · T↕B) | Tag 2 |
|---|---|---|---|
| look-01 | DAUZE-PRODUCT-287.jpg | RFM-01 Technical Jacket · 48 · 50 | RFM-02 Technical Trousers · 45 · 85 |
| look-02 | dauze-theme-product_3.jpg (DN-03's first photo) | DN-03 Overshirt · 50 · 33 | DN-02 Jeans · 50 · 70 |
| look-03 | DAUZE-PRODUCT-88.jpg | LA-42 Sweatshirt · 47 · 54 | SW-03 Sweatpants · 47 · 75 |

Then assign the template: Products → open each product in the table → Theme template → the look's name → Save
(look-01 on RFM-01 and RFM-02; look-02 on DN-03 and DN-02; look-03 on LA-42 and SW-03).

CHECK: open https://www.dauze.shop/products/ for one product per look; the outfit photo with dots appears
under the product. Report the three template names and the six products they are on.

## Part 5 — Also apply (from earlier handovers)
- HANDOVER-deposit-text.md (Winter Set text), if not done yet.

## Stop and report instead of guessing if
- a product or file name above is not found,
- a dot cannot be placed on the right garment,
- Shopify refuses a discount (limit reached, or conflicts).
