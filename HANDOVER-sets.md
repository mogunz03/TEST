# Handover: "Complete the set" offers (cart) + their automatic discounts

The theme (v34) shows an offer in the cart when a product has a "Set partner".
The discount itself is a native Shopify automatic discount: no code, applied in cart and checkout.

## Part 1 — Create the two product fields (once)
1. https://admin.shopify.com/store/dauze-the-brand/settings/custom_data → Products → Add definition.
2. Field A: Name `Set partner`, namespace and key exactly `custom.set_partner`,
   type **Product** (one product). Save.
3. Field B: Name `Set offer`, namespace and key exactly `custom.set_offer`,
   type **Single line text** (one value). Save.
4. CHECK: both appear in the list with those exact keys. Report the keys.

## Part 2 — Per pair (repeat for each pair the owner names; example DN-03 + DN-02)
1. Products → open DN-03 → bottom "Metafields": Set partner = DN-02, Set offer = `20% off`. Save.
2. Products → open DN-02 → Set partner = DN-03, Set offer = `20% off`. Save.
3. Discounts → Create discount → **Buy X get Y** → Method **Automatic discount**.
   - Title: `Set DN-03 + DN-02`
   - Customer buys: Minimum quantity of items 1 · Specific products: DN-03
   - Customer gets: Quantity 1 · Specific products: DN-02 · At a discounted value: Percentage 20
   - Maximum number of uses per order: 1
   - Combinations: leave **Product discounts unchecked**
   - Active dates: start now, no end date. Save.
4. Repeat 3 the other way round: title `Set DN-02 + DN-03`, buys DN-02, gets DN-03, 20%.
   (Both directions, not combinable: the customer gets 20% off one piece, whichever saves more.)
5. Report: the discounts created, and whether Shopify shows any as "Not active" or with a warning.

Notes: DN-02 is currently sold out in every size; the cart hides an offer whose partner has no stock,
so this pair stays invisible until DN-02 is restocked. Use the percentage in "Set offer" that matches the discount.
