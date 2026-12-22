# Handover: update the 23 DAUZE products in Shopify admin

You are working in the Shopify admin of the store DAUZE (admin.shopify.com/store/dauze-the-brand), in the browser the owner is logged into. Your job: replace the title, description, SEO fields, product type and tags of 23 products with the exact copy below, and rename 5 URL handles with redirects. Nothing else.

## Rules (follow all of them)

1. **Touch only these fields:** Title, Description, Search engine listing (Page title, Meta description, URL handle), Product type, Tags. On D-02 only, also rename the option "Taille" to "Size".
2. **Never change:** price, compare-at price, variants, sizes, inventory, images, media order, status (active/draft), sales channels, collections, vendor, theme, or any other product.
3. **Find each product by its current URL handle** (given for each product). Open Products, search the current title, open it, and confirm the handle in "Search engine listing" matches before editing. If it does not match, or the product is missing, skip it and report it.
4. **Copy text exactly**, character for character. Do not rewrite, shorten, translate or "improve" anything.
5. **Description:** open the editor's HTML view (the `<>` button), select everything, delete it, paste the given HTML, switch back, and check that the text and bullet list show.
6. **Tags:** remove every existing tag first, then add the given tags (comma-separated).
7. **URL handle:** only change it when a "New handle" is given. When you change it, make sure the checkbox **"Create a URL redirect"** (or "redirect old URL") is **ticked** before saving.
8. **Save after each product** and wait for the "Product saved" confirmation. Do one product at a time.
9. **Stop and report** instead of guessing if: a save fails, Shopify shows an error or warning, a field is missing, or anything looks different from this handover.
10. **Do not publish, delete, archive or buy anything.** Do not install apps.
11. **Work in three batches:** products 1 to 8, then 9 to 16, then 17 to 23. After each batch, give the report table for that batch and wait for the owner to say "continue".

## When you finish

Report a table with one row per product: number, new title, saved (yes/no), handle changed (yes/no/not needed), redirect ticked (yes/no/not needed), problems. Then open 3 product pages on www.dauze.shop (products 1, 11, 19) and confirm the new title and description show.

## The 23 products

### 1. current handle: `winter-bundle` (current title: WINTER BUNDLE)

- **Title:** `SET-01 Winter Set, Rust (Pre-order Deposit)`
- **Page title (SEO):** `SET-01 Winter Set Pre-order: Hoodie & Sweatpants | DAUZE`
- **Meta description:** `Pre-order the rust side-zip hoodie and oversized sweatpants set: $61 deposit today, $149.99 in total. Made to order, unisex, free delivery.`
- **Handle:** leave unchanged
- **Product type:** `Sets`
- **Tags:** `unisex, set, hoodie, sweatpants, pre-order, winter`
- **Description HTML:**
```html
<p>The SW-02 side-zip hoodie and the SW-01 oversized sweatpants, sold together in rust. Made to order: we don't mass-produce, each set is cut once it is ordered.</p>
<ul><li>Hoodie: side zips to change the silhouette, layered front panel with a central pocket</li><li>Sweatpants: wide leg, elastic waist, red cross appliqués</li><li>Matching cotton finish</li><li>Unisex. Sizes S to 2XL</li><li>Free delivery</li></ul>
<p><strong>This is a pre-order deposit.</strong></p>
<ul><li>Set price: $149.99</li><li>Deposit paid today: $61.00 (non-refundable, reserves your set)</li><li>Remaining balance: $88.99, paid by a link we email you before your set ships</li></ul>
```

### 2. current handle: `dauze-oversix` (current title: DAUZE OVERSIZE SWEATPANTS)

- **Title:** `SW-01 Oversized Sweatpants, Rust`
- **Page title (SEO):** `SW-01 Oversized Sweatpants in Rust, Unisex | DAUZE`
- **Meta description:** `Oversized unisex sweatpants in rust with red cross appliqués. Wide leg, elastic waist, back pockets. Sizes S to XL. DAUZE.`
- **New handle:** `sw-01-oversized-sweatpants-rust` (tick "Create a URL redirect")
- **Product type:** `Sweatpants`
- **Tags:** `unisex, sweatpants, joggers, wide leg, rust`
- **Description HTML:**
```html
<p>Wide, heavy-falling sweatpants in rust, marked with red cross appliqués on the front and back.</p>
<ul><li>Oversized, relaxed fit</li><li>Elastic waistband</li><li>Back patch pockets</li><li>Unisex. Sizes S to XL</li></ul>
```

### 3. current handle: `reverse-patch-fabric-hoodie` (current title: REVERSE PATCH FABRIC HOODIE)

- **Title:** `SW-02 Side-Zip Layered Hoodie, Rust`
- **Page title (SEO):** `SW-02 Side-Zip Layered Hoodie in Rust | DAUZE`
- **Meta description:** `Unisex rust hoodie with side zips, a layered reverse-fabric front panel and a large central pocket. Oversized fit, sizes S to XL.`
- **Handle:** leave unchanged
- **Product type:** `Hoodies & Sweatshirts`
- **Tags:** `unisex, hoodie, side zip, rust`
- **Description HTML:**
```html
<p>A rust hoodie built in layers: a reversed fabric panel sits over the front, with zips down both sides.</p>
<ul><li>Side zips to open or close the silhouette</li><li>Large central pocket</li><li>Oversized fit, hood</li><li>Unisex. Sizes S to XL</li></ul>
```

### 4. current handle: `dauzexbouncingwalls` (current title: DAUZExBOUNCINGWALLS V NECKLINE JERSEY)

- **Title:** `X-01 DAUZE x Bouncing Walls Jersey, Ecru`
- **Page title (SEO):** `DAUZE x Bouncing Walls V-Neck Jersey, Ecru | DAUZE`
- **Meta description:** `The DAUZE x Bouncing Walls V-neck jersey in ecru and navy. Breathable fabric, loose fit, printed crest. Unisex, sizes M to XL.`
- **Handle:** leave unchanged
- **Product type:** `T-shirts`
- **Tags:** `unisex, jersey, collaboration, bouncing walls, v-neck`
- **Description HTML:**
```html
<p>A loose V-neck jersey made with Bouncing Walls. Ecru body, navy collar and side panels, printed crest on the front.</p>
<ul><li>Breathable jersey fabric</li><li>Loose fit, short sleeves</li><li>Unisex. Sizes M to XL</li></ul>
```

### 5. current handle: `dauze-unisex-black-velvet-pants` (current title: D-P FIVE VELVET PANTS)

- **Title:** `DP-05 Velvet Cargo Trousers, Black`
- **Page title (SEO):** `DP-05 Velvet Cargo Trousers in Black, Unisex | DAUZE`
- **Meta description:** `Unisex black velvet cargo trousers with thigh pockets and adjustable ankle straps. Sizes S to XL. DAUZE.`
- **Handle:** leave unchanged
- **Product type:** `Trousers`
- **Tags:** `unisex, trousers, cargo, velvet, black`
- **Description HTML:**
```html
<p>Black velvet trousers with a cargo cut: thigh cargo pockets and ankle straps that let the hem be gathered or left loose.</p>
<ul><li>Velvet</li><li>Thigh cargo pockets</li><li>Adjustable ankle straps</li><li>Unisex. Sizes S to XL</li></ul>
```

### 6. current handle: `dauze-unisex-black-pants` (current title: A-P-12 PANTS)

- **Title:** `AP-12 Canvas Trousers, Black`
- **Page title (SEO):** `AP-12 Cotton Canvas Trousers in Black | DAUZE`
- **Meta description:** `Unisex black trousers in strong cotton canvas with semi-transparent acrylic pockets. Straight leg, sizes S to XL. DAUZE.`
- **Handle:** leave unchanged
- **Product type:** `Trousers`
- **Tags:** `unisex, trousers, canvas, black`
- **Description HTML:**
```html
<p>Straight black trousers in strong cotton canvas, with semi-transparent acrylic pockets. Durable, yet light enough for every day.</p>
<ul><li>Cotton canvas</li><li>Semi-transparent acrylic pockets</li><li>Straight leg</li><li>Unisex. Sizes S to XL</li></ul>
```

### 7. current handle: `dauze-unisex-green-technical-jacket` (current title: RFM  GREEN TECHNICAL JACKET)

- **Title:** `RFM-01 Technical Jacket, Military Green`
- **Page title (SEO):** `RFM-01 Technical Jacket in Military Green | DAUZE`
- **Meta description:** `Unisex military green technical jacket with stand collar, zip front and large bellows pockets. Matches the RFM-02 trousers. Sizes M to XL.`
- **Handle:** leave unchanged
- **Product type:** `Jackets`
- **Tags:** `unisex, jacket, technical, military green`
- **Description HTML:**
```html
<p>A military green technical jacket with a high collar, padded volume and large bellows pockets. Pairs with the RFM-02 trousers.</p>
<ul><li>Stand collar, zip front</li><li>Patch pockets at the hem, zipped sleeve pocket</li><li>Long sleeves</li><li>Unisex. Sizes M to XL</li></ul>
```

### 8. current handle: `dauzebrelaxed-fit-military-green-technical-pants` (current title: RFM GREEN TECHNICAL PANTS)

- **Title:** `RFM-02 Technical Trousers, Military Green`
- **Page title (SEO):** `RFM-02 Technical Trousers in Military Green | DAUZE`
- **Meta description:** `Relaxed unisex technical trousers in military green. Adjustable elastic waist, welt pockets, zip fly. Matches the RFM-01 jacket. Sizes M to XL.`
- **New handle:** `rfm-02-technical-trousers-military-green` (tick "Create a URL redirect")
- **Product type:** `Trousers`
- **Tags:** `unisex, trousers, technical, military green`
- **Description HTML:**
```html
<p>Relaxed technical trousers in military green, made for winter. They match the RFM-01 jacket.</p>
<ul><li>Adjustable elastic waist</li><li>Front and back welt pockets</li><li>Zip fly with lapel</li><li>Unisex. Sizes M to XL</li></ul>
```

### 9. current handle: `dauze-denim-trousers-skull-print` (current title: D-2 DENIM TROUSERS SKULL PRINT)

- **Title:** `D-02 Skull Print Denim Cargo Trousers, Black`
- **Page title (SEO):** `D-02 Skull Print Denim Cargo Trousers, Black | DAUZE`
- **Meta description:** `Baggy black denim cargo trousers with skull print, contrast stitching and zipped pockets. Sizes XS to XL. DAUZE.`
- **Handle:** leave unchanged
- **Product type:** `Trousers`
- **Tags:** `unisex, denim, cargo, skull print, black`
- **Also:** in Variants / Options, rename the option "Taille" to "Size". Do not change the size values or anything else.
- **Description HTML:**
```html
<p>Baggy black denim cargo trousers with a skull print, contrast stitching and zipped pockets on the legs.</p>
<ul><li>Denim</li><li>Skull print</li><li>Zipped cargo pockets</li><li>Baggy fit</li><li>Sizes XS to XL</li></ul>
```

### 10. current handle: `dauze-unisex-pratical-black-pants` (current title: C-L1 PRACTCAL SWEATPANTS)

- **Title:** `CL-01 Practical Sweatpants, Black`
- **Page title (SEO):** `CL-01 Practical Sweatpants in Black, Unisex | DAUZE`
- **Meta description:** `Unisex black sweatpants with layered leg panels and a relaxed fit. Sizes M to XL. DAUZE.`
- **New handle:** `cl-01-practical-sweatpants-black` (tick "Create a URL redirect")
- **Product type:** `Sweatpants`
- **Tags:** `unisex, sweatpants, joggers, black`
- **Description HTML:**
```html
<p>Black sweatpants with a layered panel across the leg. A colour that does not date, cut to wear with everything.</p>
<ul><li>Layered leg panels</li><li>Relaxed fit</li><li>Unisex. Sizes M to XL</li></ul>
```

### 11. current handle: `dauze-wide-fit-sweatpants-limited-edition` (current title: WIDE FIT PANTS LIMITED EDITION)

- **Title:** `SW-03 Upcycled Wide Sweatpants, Sand (Limited)`
- **Page title (SEO):** `SW-03 Upcycled Wide Sweatpants, Sand, Limited | DAUZE`
- **Meta description:** `Limited-edition wide sweatpants in sand with upcycled diamond knee patches, front pleats and hidden pockets. Unisex, sizes M to XL.`
- **Handle:** leave unchanged
- **Product type:** `Sweatpants`
- **Tags:** `unisex, sweatpants, wide leg, limited edition, upcycled, sand`
- **Description HTML:**
```html
<p>Full-cut sweatpants in sand, with diamond-shaped knee patches cut from upcycled garments. Limited edition.</p>
<ul><li>Adjustable drawstring waist</li><li>Front pleats</li><li>Hidden side and back pockets</li><li>Unisex. Sizes M to XL</li></ul>
<p>Made from upcycled official Los Angeles Lakers garments. DAUZE is not affiliated with or endorsed by the NBA or the Los Angeles Lakers.</p>
```

### 12. current handle: `dauze-dual-tone-patched-denim-pants` (current title: DUAL TONE PATCHED DENIM PANTS)

- **Title:** `DN-01 Two-Tone Patched Denim Trousers, Rust`
- **Page title (SEO):** `DN-01 Two-Tone Patched Denim Trousers, Rust | DAUZE`
- **Meta description:** `Unisex rust denim trousers with two-tone patchwork and a straight leg. Sizes M to XL. DAUZE.`
- **Handle:** leave unchanged
- **Product type:** `Trousers`
- **Tags:** `unisex, denim, patched, rust`
- **Description HTML:**
```html
<p>Rust denim trousers patched in a second, darker tone. Classic denim, reworked.</p>
<ul><li>Denim</li><li>Two-tone patchwork</li><li>Straight leg</li><li>Unisex. Sizes M to XL</li></ul>
```

### 13. current handle: `dauze-relax-fit-denim-wide-fit-pants` (current title: WIDE FIT PANTS)

- **Title:** `DN-02 Wide-Leg Cloud Print Jeans, Sky Blue`
- **Page title (SEO):** `DN-02 Wide-Leg Cloud Print Jeans, Sky Blue | DAUZE`
- **Meta description:** `Unisex wide-leg jeans in a sky blue cloud print. Breathable cotton-blend denim, zip and button fly. Sizes S to XL. DAUZE.`
- **New handle:** `dn-02-wide-leg-cloud-print-jeans` (tick "Create a URL redirect")
- **Product type:** `Trousers`
- **Tags:** `unisex, denim, jeans, wide leg, cloud print`
- **Description HTML:**
```html
<p>Wide-leg jeans in a sky blue cloud print, with a printed patch pocket on the front.</p>
<ul><li>Breathable cotton-blend denim</li><li>Front and back pockets</li><li>Zip and button fly</li><li>Unisex. Sizes S to XL</li></ul>
```

### 14. current handle: `dauze-unisex-quilted-reversible-jacket` (current title: QUILTED REVERSIBLE  JACKET)

- **Title:** `JK-01 Reversible Quilted Jacket, Black Flame`
- **Page title (SEO):** `JK-01 Reversible Quilted Jacket, Black Flame | DAUZE`
- **Meta description:** `Unisex reversible quilted jacket: plain black with a high collar on one side, layered flame print on the other. Sizes M to XL.`
- **Handle:** leave unchanged
- **Product type:** `Jackets`
- **Tags:** `unisex, jacket, reversible, quilted, flame print`
- **Description HTML:**
```html
<p>Two jackets in one. One side is black with a high collar and long sleeves. Turn it inside out for the layered flame print.</p>
<ul><li>Reversible</li><li>Quilted</li><li>High collar, zip front</li><li>Unisex. Sizes M to XL</li></ul>
```

### 15. current handle: `dauze-unisex-patched-pockets-patched-denim-overshirt` (current title: PATCHED POCKETS PATCHED DENIM OVERSHIRT)

- **Title:** `DN-03 Cloud Print Denim Overshirt`
- **Page title (SEO):** `DN-03 Cloud Print Denim Overshirt, Unisex | DAUZE`
- **Meta description:** `Unisex overshirt in light cloud print denim with a dual-fabric collar, puffed chest pockets and inside pocket. Sizes S to XL.`
- **Handle:** leave unchanged
- **Product type:** `Jackets`
- **Tags:** `unisex, denim, overshirt, cloud print`
- **Description HTML:**
```html
<p>An overshirt in light cloud print denim, with a dual-fabric collar and printed patch pockets at the chest.</p>
<ul><li>Cloud print denim</li><li>Dual-fabric lapel collar</li><li>Puffed chest patch pockets, inside pocket</li><li>Button front and cuffs</li><li>Unisex. Sizes S to XL</li></ul>
```

### 16. current handle: `dauze-unisex-winter-trench-coat` (current title: D-1 TRENCH COAT)

- **Title:** `D-01 Double Trench Coat, Black`
- **Page title (SEO):** `D-01 Double Trench Coat, Black Quilted Winter | DAUZE`
- **Meta description:** `Unisex black double trench coat: a quilted long coat layered under a second shell, with a detachable layer and high collar. Sizes M to XL.`
- **Handle:** leave unchanged
- **Product type:** `Coats`
- **Tags:** `unisex, coat, trench, quilted, winter, black`
- **Description HTML:**
```html
<p>Two coats in one construction: a quilted long coat layered under a second shell. Built for winter.</p>
<ul><li>Double-layer construction</li><li>Detachable layer</li><li>Quilted, long length</li><li>High collar</li><li>Unisex. Sizes M to XL</li></ul>
```

### 17. current handle: `dauze-unisex-patched-sweatshirts-limited-edition` (current title: LA-42  PATCHED SWEATSHIRTS LIMITED EDITION)

- **Title:** `LA-42 Upcycled Patchwork Sweatshirt (Limited)`
- **Page title (SEO):** `LA-42 Upcycled Patchwork Sweatshirt, Limited | DAUZE`
- **Meta description:** `Limited-edition unisex patchwork sweatshirt in sand, black and printed fabrics, partly upcycled. Sizes M to XL. DAUZE.`
- **Handle:** leave unchanged
- **Product type:** `Hoodies & Sweatshirts`
- **Tags:** `unisex, sweatshirt, patchwork, limited edition, upcycled`
- **Description HTML:**
```html
<p>A patchwork sweatshirt: sand, black and printed fabrics, partly cut from upcycled garments, joined into one piece. Limited edition.</p>
<ul><li>Patchwork construction</li><li>Unisex cut, made for every body</li><li>Sizes M to XL</li></ul>
<p>Made from upcycled official Los Angeles Lakers garments. DAUZE is not affiliated with or endorsed by the NBA or the Los Angeles Lakers.</p>
```

### 18. current handle: `dauze-unisex-dual-tone-puffed-pockets-patched-denim-overshirt` (current title: PUFFED POCKETS PATCHED DENIM OVERSHIRT)

- **Title:** `DN-04 Two-Tone Denim Overshirt, Puffed Pockets, Rust`
- **Page title (SEO):** `DN-04 Two-Tone Denim Overshirt, Rust | DAUZE`
- **Meta description:** `Unisex rust denim overshirt with two-tone patches and zipped puffed pockets. Button front, long sleeves, sizes M to XL.`
- **Handle:** leave unchanged
- **Product type:** `Jackets`
- **Tags:** `unisex, denim, overshirt, patched, rust`
- **Description HTML:**
```html
<p>A rust denim overshirt with two-tone patches and large puffed pockets with zips at the hem.</p>
<ul><li>Denim</li><li>Two-tone patches</li><li>Zipped puffed pockets, chest pockets</li><li>Button front, long sleeves</li><li>Unisex. Sizes M to XL</li></ul>
```

### 19. current handle: `dauze-vegan-leather-unisex-double-layer-bomber-jacket` (current title: H-1 DOUBLE BOMBER JACKET)

- **Title:** `H-01 Double Bomber Jacket, Black Vegan Leather`
- **Page title (SEO):** `H-01 Double Bomber Jacket in Black Vegan Leather | DAUZE`
- **Meta description:** `Unisex black double bomber jacket in vegan leather with a heat-sensitive finish and a detachable layer. Sizes M to XL. DAUZE.`
- **Handle:** leave unchanged
- **Product type:** `Jackets`
- **Tags:** `unisex, jacket, bomber, vegan leather, black`
- **Description HTML:**
```html
<p>A black double bomber: a vegan leather layer over a second jacket, with a heat-sensitive finish.</p>
<ul><li>Vegan leather</li><li>Double-layer construction, detachable layer</li><li>Stand collar, zip front, flap pockets</li><li>Unisex. Sizes M to XL</li></ul>
```

### 20. current handle: `dauze-unisex-oversized-down-winter-jacket` (current title: OR-5 OVERSIZED ARMOR JACKET)

- **Title:** `OR-05 Oversized Armor Puffer Jacket, Black`
- **Page title (SEO):** `OR-05 Oversized Armor Puffer Jacket, Black | DAUZE`
- **Meta description:** `Unisex oversized black puffer jacket with glossy quilted panels and a high collar. Room to layer. Sizes M to XL. DAUZE.`
- **Handle:** leave unchanged
- **Product type:** `Jackets`
- **Tags:** `unisex, jacket, puffer, oversized, winter, black`
- **Description HTML:**
```html
<p>An oversized black puffer built like armour: glossy quilted panels, a high collar and room to layer underneath.</p>
<ul><li>Oversized fit</li><li>Quilted, padded</li><li>High zip collar</li><li>Unisex. Sizes M to XL</li></ul>
```

### 21. current handle: `dauze-unisex-oversized-vegan-leather-winter-heay-jacket` (current title: T-9 OVERSIZED VEGAN LEATHER JACKET)

- **Title:** `T-09 Oversized Vegan Leather Jacket, Black`
- **Page title (SEO):** `T-09 Oversized Vegan Leather Jacket, Black | DAUZE`
- **Meta description:** `Unisex oversized black jacket in premium vegan leather, double-layer construction with utility pockets. Sizes M to XL. DAUZE.`
- **New handle:** `t-09-oversized-vegan-leather-jacket-black` (tick "Create a URL redirect")
- **Product type:** `Jackets`
- **Tags:** `unisex, jacket, vegan leather, oversized, winter, black`
- **Description HTML:**
```html
<p>A heavy, oversized black jacket in premium vegan leather, built in two layers with a utility front.</p>
<ul><li>Vegan leather</li><li>Double-layer construction</li><li>Utility pockets</li><li>Oversized fit</li><li>Unisex. Sizes M to XL</li></ul>
```

### 22. current handle: `dauze-dual-toned-hooded-quilted-winter-jacket` (current title: HOODED QUILTED JACKET)

- **Title:** `JK-02 Hooded Quilted Puffer, Ice Blue and Black`
- **Page title (SEO):** `JK-02 Hooded Puffer Jacket, Ice Blue and Black | DAUZE`
- **Meta description:** `Unisex hooded puffer jacket in metallic ice blue and black. Quilted and padded for winter, zip front, chest pocket. Sizes S to XL.`
- **Handle:** leave unchanged
- **Product type:** `Jackets`
- **Tags:** `unisex, jacket, puffer, hooded, quilted, winter`
- **Description HTML:**
```html
<p>A hooded puffer in metallic ice blue, cut through with black shapes. Warm for winter, loud in colour.</p>
<ul><li>Quilted, padded</li><li>Two-tone: metallic ice blue and black</li><li>Hood, zip front, chest pocket</li><li>Long sleeves</li><li>Unisex. Sizes S to XL</li></ul>
```

### 23. current handle: `dauze-white-t-shirt-with-contrast-slogans` (current title: T-SHIRT WITH CONTRAST SLOGANS)

- **Title:** `TS-01 Foam Print T-Shirt, White`
- **Page title (SEO):** `TS-01 Foam Print T-Shirt in White, Unisex | DAUZE`
- **Meta description:** `Unisex white T-shirt with a raised blue foam print on the front. Round neck, short sleeves, sizes S to XL. DAUZE.`
- **Handle:** leave unchanged
- **Product type:** `T-shirts`
- **Tags:** `unisex, t-shirt, foam print, white`
- **Description HTML:**
```html
<p>A white T-shirt with a raised blue foam print on the front.</p>
<ul><li>Contrast foam print</li><li>Round neck, short sleeves</li><li>Unisex. Sizes S to XL</li></ul>
```
