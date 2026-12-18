# DAUZE storefront: audit, restyle and fix handover

You are working in my Chrome browser on my Shopify store. Do the work below in order. Report back after each phase before you start the next one.

## 0. Context

- **Brand:** DAUZE, a luxury fashion label. Live store: https://www.dauze.shop. Admin store handle: `dauze-the-brand` (admin.shopify.com/store/dauze-the-brand).
- **Live theme:** `dauze-theme-fixed-v17`, a custom Shopify Horizon theme (schema "Savor") with custom sections whose names end in `-becane`.
- **Ignore these themes:** `dauze-theme-fixed-v18`, `dauze-theme-fixed-v19`, `dauze-bisect` and `dauze-bisect2` are old uploads. Don't publish, edit or use them as a base. Tell me if they still exist; I'll delete them myself.
- **Code repository:** the code is on GitHub: `mogunz03/TEST`, branch `claude/modest-ptolemy-3e496u`. I'm signed in to GitHub in this browser. On a file's page, the "Copy raw file" button copies its exact contents.
- **Admin access:** I'm signed in to Shopify admin in this browser. Use that session, and never ask me for passwords.

## 1. Safety rules (always apply)

1. **Work on a copy.** Before you change any code or theme setting, go to Online Store → Themes → `dauze-theme-fixed-v17` → ⋯ → **Duplicate**, then rename the copy to `dauze-v20-work`. Make every theme change in that copy. Don't publish it; I'll publish after I've checked the preview.
2. **Menus and pages are store-wide.** Changes to Navigation menus and to page content/visibility affect the live site immediately. Before each such change, list it and wait for my "yes".
3. **What you must not change:** never delete products, pages, collections, menus, files or themes. Never change prices, inventory, payments, shipping, domains, apps or staff.
4. **Don't publish or unhide anything.** Hidden or draft pages, including "Feed (Hidden)", stay as they are.
5. **Never add a new setting to `sections/product-becane.liquid`.** Adding a setting there (`pin_info`) once made every product page return 404. CSS-only edits are fine. After any edit to that file, open 3 product pages in the copy's preview to confirm they still load.
6. **Don't add new JavaScript files or apps.** Reuse what exists and prefer CSS. Small inline scripts that the existing sections already use are the limit.
7. **Back up before you edit.** Before editing any code file, copy its full original contents into your notes, so the edit can be undone.
8. **When unsure, stop and ask.** If something is ambiguous, or the action can't be undone, ask me.

## 2. What is already known (from a crawl of the live site on 2026-12-18)

- **43 internal URLs crawled.** All return 200, except:
  - **`/lab` gives 404.** The menu item "THE LAB" points to `/lab`, but the real page is `/pages/the-lab`, which returns 200. It is linked on every page.
  - `/account` redirects (302) to Shopify customer accounts. That is normal.
- **No external links exist on the site at all.** There are no Instagram, YouTube or TikTok links, because the social URLs in theme settings are empty.
- **The Gallery page uses the wrong template.** `/pages/gallery` renders with template `page`, not `page.gallery`, so my custom "Editorial gallery" layout doesn't show.
- **Pages in admin (from my screenshot):** Your Privacy Choices, Feed (Hidden), ABOUT US, SHIPPING POLICY, THE LAB, GALLERY, REFUND AND RETURN, PRIVACY POLICY, TERMS OF SERVICES.
- **Home page placeholders:** the home page still has placeholder blocks titled "SECTION ONE / TWO / THREE".
- **Size charts:** I fill in the size-chart data myself. Don't invent sizes.

## 3. Phase 1: full audit (read only, change nothing)

Produce one table with these columns: **Item | Where | Problem | Proposed fix | Needs my approval? (Y/N)**.

**a. Links.** On the live site (desktop width, then a ~390px-wide window):
- Click every link in the bottom pill menu, the burger/menu panel, the footer menu, the footer newsletter area, the home page, one collection page, two product pages, the cart and every visible page.
- Record any link that leads to a 404, a "not found" message, a file download or another domain (for example `dauze.store`), or that does nothing.
- Also open Content → **Menus**. For each menu, list every item and its target, and flag any item whose target is a typed address rather than a picked Page, Collection or Product.

**b. Pages.** For every **visible (published)** page in Online Store → **Pages**:
- Open it on the live site and confirm it loads.
- Note the template it uses (Pages → the page → Theme template).
- Note whether it's empty, shows placeholder text, or looks unlike the rest of the site.
- Do the same for: home, `/collections/all`, every collection in the menu, 3 product pages, `/cart`, `/search?q=a` and the 404 page.

**c. Social links.**
- In the theme copy, go to Customize → Theme settings → **Social media**, and list which fields are empty.
- **Don't guess my handles.** Ask me for the exact Instagram / YouTube / TikTok URLs.

**d. Gallery and product gallery pages.**
- Open the GALLERY page and THE LAB page, and any page you find that shows products or photos in a grid.
- Describe what's broken: missing images, empty tiles, wrong template, overlapping footer, unclickable items.
- Open the GALLERY page in the theme editor and list its sections.

Stop here and send me the table.

## 4. Phase 2: fixes (in the `dauze-v20-work` copy, after my approval)

1. **THE LAB link.** In Content → Menus, change THE LAB's link by picking **Pages › THE LAB** from the dropdown (store-wide, so ask first). Fix any other typed-address menu item the same way.
2. **Code update 1: the menu-link safety net.** In the copy: Edit code → `snippets/dauze-link.liquid` → replace the whole file with the version from GitHub: `https://github.com/mogunz03/TEST/blob/claude/modest-ptolemy-3e496u/snippets/dauze-link.liquid`. It sends bare paths like `/lab` to `/pages/the-lab`.
3. **Code update 2: the new "Shop the look" section.** In the copy: Edit code → `sections` → **Add a new section** named `shop-the-look`. Delete the starter code and paste the full file from `https://github.com/mogunz03/TEST/blob/claude/modest-ptolemy-3e496u/sections/shop-the-look.liquid`.
   - Check that the pasted file ends with `{% endschema %}`, then save.
   - If Shopify shows an error, stop and send me the exact error text.
4. **Gallery template.** Pages → GALLERY → Theme template → choose **gallery** (store-wide, so ask first). Then, in the copy's Customize, open the Gallery page and confirm the "Editorial gallery" section shows its colour-block placeholders.
5. **Social links.** Fill them in only with the URLs I give you.
6. **Other issues from the audit table:** fix only the ones I approved.

After each step, preview the copy (Themes → `dauze-v20-work` → ⋯ → Preview) and recheck the affected pages.

## 5. Phase 3: consistent design (in the copy, CSS and theme settings only)

Make every page (stock pages such as contact, search, 404, blog, policies and account included) match the custom pages. Design rules:

- **Background:** one colour everywhere, `#f4f4f4`.
- **Text:** `#0a0a0a`. Accent (hover on main buttons, cart badge, selected dot): brand orange `#ef5000`, with white text on orange.
- **Type:** small and quiet. 11–12px, uppercase, letter-spacing about 0.04–0.08em for labels, menus and buttons. No bold headlines and no big hero type.
- **Corners:** subtle. Use `border-radius: var(--dz-r-ctl)`, which is defined as `clamp(4px, 0.75em, 8px)`. Nothing square, nothing pill-shaped except the existing bottom menu.
- **Motion:** opacity fades only. No slides, scale or bounce.
- **Icons:** use the theme's `dauze-icon` snippet (thin 1.25px stroke), never the stock Shopify icons.
- **Footer:** the blurred glass footer is the same on every page. Content must never be hidden under the fixed footer or the bottom menu (the theme already reserves this space on all pages except home; check that it works on each page).
- **Phone layout:** centred newsletter email field in the footer; buttons full width where they already are.
- **Reference look:** Maison Margiela / Zara / Gucci minimalism.

**Where to make the changes:** shared styles are in `snippets/dauze-tokens.liquid`, which has a "stock-page restyle" block scoped by `request.page_type`. Add CSS there, not in many places.

- Before you save, list the pages you'll restyle and what changes.
- After saving, screenshot each page at desktop width and at ~390px wide in the copy's preview, and send me the screenshots.

## 6. Phase 4: connect the theme to the existing store data (visible content only)

There is no separate database. "The database" means the store's own data: Products, Collections, Pages and Menus. Connect the theme to it as follows:

- **Menus:** they point only to **visible/published** pages and to collections and products that exist and are active. If an item points to a hidden page, a draft page or one that doesn't exist, list it and ask before removing or repointing it.
- **Home, Gallery and "Shop the look" sections:** in the copy, they use real, active products and collections (picked from the store, not typed URLs). Placeholder blocks ("SECTION ONE/TWO/THREE") stay until I give you content; just list them.
- **Footer menu, policies and contact:** they link to the visible policy pages (Shipping, Refund and Return, Privacy, Terms) and to About Us.
- **Hidden pages:** never link hidden pages ("Feed (Hidden)") anywhere.

If "the database" should mean something else (an app, a spreadsheet, metafields or an external system), stop and ask me before you do anything.

## 7. Final report

Send me:

1. The audit table with a status column (fixed / waiting on me / not fixed + why).
2. A list of every file edited in `dauze-v20-work` and every store-wide change (menus, page templates).
3. The before/after screenshots.
4. The preview link of `dauze-v20-work`, so I can check it before I publish it myself.
