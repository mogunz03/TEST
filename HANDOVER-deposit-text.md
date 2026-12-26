# Handover: Winter Set deposit text (admin only, no theme change)

Why: visitors outside the eurozone see the deposit converted at the top (e.g. "$76 USD"),
but the description lists fixed euro amounts. Text that names no amounts is true in every currency.

1. Open https://admin.shopify.com/store/dauze-the-brand/products and open
   **SET-01 Winter Set, Rust (Pre-order Deposit)** (handle `winter-bundle`).
2. In the Description, find the block that starts with **This is a pre-order deposit.**
   and its three bullets (Set price €138.00 / Deposit paid today €69.00 / Remaining balance €69.00).
3. Replace those three bullets with exactly these three (keep the bold line above them):
   - The price shown above is a deposit: 50% of the set price. It reserves your set.
   - The other 50% is paid by a link we email you before your set ships.
   - Full set price: twice the deposit.
4. Do not change the price, the variants or anything else. Save.
5. CHECK: open https://www.dauze.shop/products/winter-bundle and confirm no "€138" or "€69" remains in the text.
6. Report: done / the text as it now reads.
