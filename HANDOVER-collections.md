# DAUZE: Chapter 01 collection (admin only, no theme upload)

For the Claude Chrome extension, working in the Shopify admin of **dauze-the-brand**
(admin.shopify.com/store/dauze-the-brand). Do the steps **in order**. After each step,
do its CHECK. If a check fails, stop and report what you see. Don't carry on.

Do NOT touch: product names, prices, descriptions, the theme, The Lab collection
(neither its products nor its description), or any page.

---

## Step 1: Create the "Chapter 01" collection

1. Products → Collections → **Create collection**.
2. Title: `Chapter 01`
3. Description: leave empty.
4. Collection type: **Manual**.
5. Search engine listing (bottom, "Edit"):
   - Page title: `Chapter 01 | DAUZE`
   - Meta description: `DAUZE Chapter 01: the full current collection. Small runs of trousers, denim, outerwear and knitwear, made to be worn often and kept.`
   - URL handle: `chapter-01` (exactly; the address becomes /collections/chapter-01)
6. Publishing / Sales channels: make sure **Online Store** is ticked.
7. Save.

CHECK: open https://www.dauze.shop/collections/chapter-01. The page loads; it's OK if it shows 0 items.

## Step 2: Add ALL products to Chapter 01 (Lab pieces included)

1. Products (the main product list). Clear any filters; the view must be **All**.
2. Tick the header checkbox to select every product on the page. If Shopify offers
   "Select all 23+ products", click it.
3. **More actions (…)** → **Add to collection(s)** → tick **Chapter 01** → Save.

CHECK: https://www.dauze.shop/collections/chapter-01 shows **23 items**, the same
number https://www.dauze.shop/collections/all shows. It must include the Lab pieces
(for example DP-05 Velvet Cargo Trousers, AP-12 Canvas Trousers) and the Winter Set.
If it's fewer than 23, report which are missing.

## Step 3: Point the menu at it, remove the old collections from the menu

1. Online Store → **Navigation** → open the **Main menu** (the menu with Chapter 01,
   The Lab, Genesis Capsule, Must Have, Gallery, About Us).
2. Click the **Chapter 01** item → change its link to **Collections → Chapter 01**.
   Keep the name `Chapter 01`.
3. Delete the **Genesis Capsule** item and the **Must Have** item (and any sub-items).
4. Leave the order like this: Chapter 01, The Lab, then the rest as they are.
5. Save menu.
6. Check the **Footer** menu too: if it has Genesis Capsule or Must Have, delete them
   and save.

CHECK: on https://www.dauze.shop, the header shows `CHAPTER 01 23` and `THE LAB 10`.
Clicking CHAPTER 01 opens /collections/chapter-01. Open MENU: Genesis Capsule and
Must Have are gone.

## Step 4: Delete the two old collections

1. Products → Collections → **Must Have** → Delete collection (bottom of the page).
   This deletes only the collection. The products stay.
2. Same for **Genesis Capsule**.

CHECK: Products → Collections lists only **Chapter 01** and **The Lab** (plus any
hidden/system ones that were already there). Products → All still shows all 23 products.

## Step 5: Redirect the old addresses

Online Store → Navigation → **URL Redirects** (or Settings → Apps and sales channels →
Online Store → URL redirects, depending on the admin version) → **Create URL redirect**, twice:

| Redirect from | Redirect to |
|---|---|
| `/collections/must-have` | `/collections/chapter-01` |
| `/collections/genesis-capsule` | `/collections/chapter-01` |

CHECK: opening https://www.dauze.shop/collections/must-have and
https://www.dauze.shop/collections/genesis-capsule both land on Chapter 01.

---

## Report back

- Number of items on /collections/chapter-01 (expected 23)
- Number on /collections/the-lab (expected 10, unchanged)
- Menu items in order
- Both redirects working: yes/no
- Anything that didn't match these steps
