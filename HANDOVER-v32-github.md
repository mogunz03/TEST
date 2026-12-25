# DAUZE v32: connect the theme to GitHub, add Chapter 02

## Part 1: connect Shopify to GitHub (you, about 3 minutes, once)

Do this part yourself, not through the extension: it signs in to GitHub and grants access.

1. Shopify admin → Online Store → **Themes**.
2. Top right: **Add theme → Connect from GitHub**.
3. If asked, **Log in with GitHub** and **install the Shopify GitHub app**. Give it access to
   the repository **mogunz03/TEST** (choosing "only select repositories" is enough).
4. Back in Shopify, choose: account **mogunz03** → repository **TEST** → branch **shopify-theme** → **Connect**.
5. A new theme appears in the theme library, named after the branch (TEST/shopify-theme).
   It is **not published**: your live site doesn't change yet.

From now on: what I push to `shopify-theme` shows up in that theme on its own (no zips), and
what you change in its theme editor is saved back to GitHub (nothing gets overwritten).

## Part 2: Chapter 02 (admin; the extension can do this)

The main menu already has a **Chapter 02** item, but it points to the homepage. The new header
skips links to the homepage (the logo already goes there), so as it stands Chapter 02 would
**not** appear. Fix:

1. Products → Collections → **Create collection**: title `Chapter 02`, type **Manual**,
   URL handle `chapter-02`, Online Store ticked, no products yet. Save.
2. Online Store → Navigation → **Main menu** → click the existing **Chapter 02** item →
   change its link to **Collections → Chapter 02**. Keep the name.
3. Drag the items into this order: **Home, Chapter 01, The Lab, Chapter 02, Gallery, About Us**.
   (The first two after Home stay in the bar on phones too; Chapter 02 is third, so on phones
   it sits in MENU and The Lab stays visible.) Save.

CHECK: https://www.dauze.shop/collections/chapter-02 loads (0 items).

## Part 3: preview and publish (you)

Themes → the GitHub theme → **⋯ → Preview**. Check:

- Homepage: the orange **SOON / KINTENDI KULT** video cover, then **CHAPTER 01 / SEE**
  (SEE opens Chapter 01).
- Header (desktop): `CHAPTER 01 23 · THE LAB 10 · CHAPTER 02 SOON`. On a phone, Chapter 02 is in MENU.
- No sideways scrolling on a laptop (the footer bars used to overflow between about 750 and 1400px wide).
- Night mode: the DAUZE logo stays **orange** (it turned blue before).
- Prices read **€499**, not 0499 (collection, product, cart, search).
- Cart: same fonts, black Checkout that turns orange on hover, title 50px under the header.
- Search (MENU → search "pants") and a wrong address (e.g. /pages/x): same style as the rest.
- A policy page: subheadings such as DAMAGES AND ISSUES in small capitals.

If it's right: **⋯ → Publish**. Keep dauze-theme-v28 and v31 in the library as backups.

Not changed on purpose: Gallery (still waiting for the 16 Instagram photos + IMG_0858.jpg in
Content → Files), The Lab description text (admin), product content.
