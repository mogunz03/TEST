# Becane's site structure applied to DAUZE: step 1 spec

What we're doing: rebuild DAUZE on the same site **system** as becaneparis.com (grid, bars, page types, information layout), and keep DAUZE's own name, logo, photos, words, products and font.

Everything below was read from becaneparis.com on 2026-12-18: the home page, `/indexes/products`, one Look, one Story, the size guide, one product page, and the site's CSS.

Their site is a custom Next.js build connected to Shopify. Ours stays a Shopify theme (Liquid and CSS). We copy the **structure**, not their code.

---

## 1. Base system (tokens)

| Token | Becane | DAUZE now | DAUZE step 1 |
|---|---|---|---|
| Page background | `#f6f6f6` | `#f4f4f4` | `#f4f4f4` (keep) |
| Bar/panel background | `#ffffff` (white "inner background") | glass blur | **white bars on the grey page** |
| Text | `#0a0a0a` | `#0a0a0a` | same |
| Secondary text / disabled | `#b2b2b2` | opacity 0.6 | `#b2b2b2` |
| Hover text | `#666` | orange | `#666` for text links; **orange stays** for Add to cart and checkout only |
| Divider | `#e6e6e6`, 0.5px | 1px rgba | `#e6e6e6`, 0.5px |
| Radius | 3px outer, 1px inner | clamp(4–8px) | 3px outer, 1px inner |
| Bar height | 28px desktop, 33px phone | — | same |
| Grid | 12 columns, 30px margin, 20px gutter (designed at 1440 wide; phone at 393) | none | same 12-column grid |
| Type | 8–12px, uppercase labels, letter-spacing 0.02–0.04em, one font | 11px uppercase | same scale, **our own font** |
| Motion | opacity 0.3s, height 0.3s ease-out | opacity | same |
| Overlay | `rgba(245,245,245,.8)` + blur 5px | blur | same |

## 2. Page skeleton (every page)

1. **Header, fixed at top-left, 20px from the edges.** Two stacked white bars that together form one rounded block:
   - Line 1: the DAUZE logo (small, about 10px tall).
   - Line 2: `SHOP 27 · STORIES 04 · MENU · CART 00` (live counts).
   - "Menu" drops more white bars down from the header (one bar per link).
   - "Cart" opens the cart as a panel under the header.
   - The bottom pill menu goes away.
2. **Top-right info bar.** A small white bar showing where you are: `CATEGORY 01 / 02`, `IMG 01 / 06`, `LOOK 01 / 11`, `STORY 01 / 04`.
3. **Content** sits on the 12-column grid, centred. Images span about 8 columns. The first product image fills the screen height.
4. **Footer:**
   - A short **manifesto** paragraph, centred, 4 columns wide, with 100px of space above and below. **This must be DAUZE's own text; you write it.**
   - Then **bottom bars** that stick to the bottom edge. Left: `TERMS · SHIPPING · SIZE GUIDE`. Right: `EMAIL · INSTAGRAM`.
   - The blurred glass footer and the newsletter block go away. The newsletter moves into the Menu dropdown as one bar.

## 3. Page types

| Becane page | Address there | DAUZE equivalent (Shopify) |
|---|---|---|
| Home = current collection | `/` | home → current drop: a full-height image or video, the drop name, `PRODUCTS 14 · DISCOVER` bar |
| Shop index | `/indexes/products` | `/collections/all`: products **grouped by category**, each group numbered (`01`, `02`), with a count per group |
| Look | `/looks/<drop>` | new `page.look` template: `LOOK 01 / 11`, model height and size, buyable pieces bar (uses the "Shop the look" section) |
| Story | `/story/<name>` | GALLERY becomes **Stories**: photos, a credits list (photographer, stylist, production, MUA, hair, nails), featured products bar |
| Product | `/products/<handle>` | `product-becane` restructured (see §4) |
| Text pages | `/page/terms-of-service`, `/page/shipping-policy`, `/page/size-guide` | Shopify policy pages plus a new **Size guide** page (you write the data) |

## 4. Product page (structure, top to bottom)

1. **Gallery:** centred, first image full screen height; the top-right bar shows `IMG 01 / 06`.
2. **Info panels.** White bars stacked on the side, each bar one piece of information:
   - `NAME · COLOUR` / `PRICE` / `CATEGORY`
   - **Colour:** a row of colour names (not swatches)
   - **Size:** `S M L XL` in one bar, with per-size quantity kept from our version
   - **Details:** description, bullet facts, "The model is 1.85 and wears L"
   - **Materials**
   - **Shipping**
   - **Shop the look:** the other pieces from the same look, `PRODUCTS 02 / 14`
3. **Add-to-cart bar:** `ADD TO CART ———— 230 EUR` as one bar, full width of the panel. It **stays orange on hover** (your rule).
4. **Rule:** no new section settings in `product-becane.liquid`. Structural changes go in markup and CSS only, then 3 product pages are checked for 200.

## 5. What we do NOT take from Becane

- The "Eurostile Becane" font: it's their custom font.
- Their logo, photos, product names, "Heroines" naming, credits and the manifesto text ("Born on the road…").
- The text-shuffle and loading-shine animations (they need extra JavaScript).
- Their exact class names or code. We rebuild the structure in our own theme.

## 6. Build order for step 1

1. Tokens and grid (§1) in `snippets/dauze-tokens.liquid`. Nothing visible breaks.
2. Header bars and Menu/Cart dropdowns, replacing the bottom pill menu.
3. Footer manifesto and bottom bars, replacing the glass footer.
4. Top-right info bar on product, collection, look and story pages.
5. Product page panels (§4).
6. Shop index grouped by category.
7. Look template, Stories, Size guide page.

Each step is built in a duplicate theme, tested at 1440px and 390px wide, and previewed by you before the next one starts.

## 7. Needed from you

- **Font.** Pick one licensed font (a Google Font or one you own). I'd suggest a narrow grotesk, for example "Archivo Narrow" or "Space Grotesk"; your choice.
- **Manifesto.** DAUZE's manifesto: 2–3 sentences in your voice.
- **Content for Looks and Stories:** model height and size per look, plus Stories credits when you have them.
