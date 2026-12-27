# How Becane sells: looks, products, cross-sell (study, Dec 2026)

Source: becaneparis.com, read from its page data and walked on desktop (1440) and phone (390).
Tech: custom Next.js site, content in Sanity CMS, Shopify used only for products, cart and checkout.

## 1. The look is how you browse; the product is what you buy
- The homepage IS the collection: "HEROINES DROP", 11 looks, each a model walking (video).
- Catalogue: 27 products, 11 looks. Some pieces recur: the Nikita body is in 6 looks, the Trinity pant in 3.
- Each look has: a name (THE VELVET), number (LOOK 09/11), a walking video, a 360° turn
  ("262° / 360°" scrubber made of ~40 frames), and the products worn (1 to 3).

## 2. The look page gives fit information, not a discount
- SIZE 178CM (model height), then the size worn per piece: BODY S, JACKET S.
  This answers "which size do I take?" before the customer opens a product. It is the strongest
  selling idea on the site.
- Bottom bar: one chip per product (thumbnail, name, VIEW). Clicking opens that product's page.
  Phone: a "2 PRODUCTS" button opens a sheet with name, price, photo per piece.
- No "add the whole look" button, no bundle, no set price, no discount anywhere.

## 3. The product page links back to its look and sideways to the catalogue
- Under the header: a "SHOP THE LOOK" strip, with thumbnails of every piece of this product's look
  (current one framed). One click goes to the other piece's page.
- Top right: "PRODUCTS 12 / 14" strip, previous/next product, so you browse
  product to product without going back to a grid.
- "IMG 01 / 05" thumbnail strip, sizes as a plain vertical list (sold out greyed),
  DETAILS / MATERIALS / SHIPPING, sticky black "ADD TO CART — 490 EUR" bar.
- Each product belongs to ONE main look (data field `look` on the product).

## 4. What this means for DAUZE
| Becane does | DAUZE today | Gap |
|---|---|---|
| Homepage = lookbook of full outfits | Homepage = hero video + carousel | Needs full-body outfit shots on a consistent background. DAUZE has ~4 usable ones today. |
| Look page: model height + size worn per piece | Nothing | Cheapest high-value add: works with photos you already have. |
| Product page "Shop the look" strip of the other pieces | Hotspot section, one template per look | Strip is simpler, scales, and needs no positions or templates. |
| Previous/next product | Back button | Easy to add. |
| No discounts | 20% set discount planned | Contradicts a luxury positioning. |

## 5. Recommendation
1. Replace "one template per look + hotspots" with a native Shopify **Look** content type
   (metaobject: name, photo or video, model height, sizes worn, products). One product field `Look`
   points to it. The product page shows the Becane-style strip automatically; each look gets its own page.
   All editable in admin, so the extension can fill it.
2. Put fit info (model height + size worn) on every look.
3. Keep the cart "Complete the set" line but WITHOUT a discount: show it as "Complete the look".
4. Plan the next shoot for this: every look full-body, same background, front/side/back, plus a short walk clip.
