package script.outpost.systems;

import script.dictionary;
import script.menu_info;
import script.menu_info_types;
import script.obj_id;
import script.library.outpost_release.Entry;
import script.library.outpost_systems_menu;
import script.library.outpost_systems_trade;
import script.library.outpost_systems_trade.Quote;
import script.library.sui;
import script.library.utils;

/** Quote an explicitly installed item. Neither party can trigger a payment from this script. */
public class exchange extends outpost_systems_menu
{
    static final String INVITATION = "outpost.systems.priceInvitation";
    static final int REVIEW = menu_info_types.SERVER_MENU46;
    private static final int OFFER = menu_info_types.SERVER_MENU44;
    private static final int CANCEL = menu_info_types.SERVER_MENU45;

    private static Entry listing(obj_id item, obj_id seller) throws InterruptedException
    {
        Entry e = binding(item, "exchange", "galaxy.economy/1");
        if (e == null || item.getValue() != e.number("stock") || !hasScript(item, "outpost.systems.exchange")
            || !isObjectPersisted(item) || !isIdValid(seller) || !isPlayer(seller) || isInSecureTrade(item)
            || !hasScript(seller, field_station.ACTOR))
            return null;
        obj_id bag = utils.getInventoryContainer(seller);
        return isIdValid(bag) && bag.equals(getContainedBy(item)) ? e : null;
    }

    private static obj_id customer(obj_id seller)
    {
        obj_id buyer = getIntendedTarget(seller);
        if (!isIdValid(buyer))
            buyer = getLookAtTarget(seller);
        return isIdValid(buyer) && isPlayer(buyer) && !seller.equals(buyer) && atConsole(buyer, seller) ? buyer : null;
    }

    private static String[] invitation(obj_id buyer, obj_id seller) throws InterruptedException
    {
        if (!atConsole(buyer, seller) || !utils.hasScriptVar(buyer, INVITATION))
            return null;
        String[] note = utils.getStringArrayScriptVar(buyer, INVITATION);
        if (note == null || note.length != 5 || Long.parseLong(note[4]) <= getCalendarTime() * 1000L)
        {
            utils.removeScriptVar(buyer, INVITATION);
            return null;
        }
        return note[0].equals(seller.toString()) ? note : null;
    }

    /** Only a buyer who opens this seller's radial ever receives the price dialog. */
    static void reviewMenu(obj_id seller, obj_id buyer, menu_info menu) throws InterruptedException
    {
        String[] note = invitation(buyer, seller);
        if (note == null)
            return;
        Entry e = listing(obj_id.getObjId(Long.parseLong(note[1])), seller);
        if (e != null && e.fingerprint.equals(note[2]))
            offerMenu(e, seller, buyer, menu, REVIEW, "Review offered price");
    }

    static void beginReview(obj_id seller, obj_id buyer) throws InterruptedException
    {
        String[] note = invitation(buyer, seller);
        if (note == null)
            return;
        obj_id item = obj_id.getObjId(Long.parseLong(note[1]));
        Entry e = listing(item, seller);
        if (!chose(e, seller, buyer, REVIEW) || !e.fingerprint.equals(note[2]))
            return;
        dictionary data = new dictionary();
        data.put("seller", seller);
        data.put("buyer", buyer);
        data.put("revision", note[3]);
        data.put("pin", e.fingerprint);
        if (!messageTo(item, "outpostReviewQuote", data, 0, false))
            tell(buyer, "The offered item is unavailable. Ask the seller for a new quote.");
    }

    public int OnObjectMenuRequest(obj_id self, obj_id player, menu_info menu) throws InterruptedException
    {
        Entry e = listing(self, player);
        offerMenu(e, self, player, menu, OFFER, "Quote to selected buyer");
        if (e != null && outpost_systems_trade.currentOffer(e.id, self, player) != null)
            offerMenu(e, self, player, menu, CANCEL, "Cancel current quote");
        return SCRIPT_CONTINUE;
    }

    public int OnObjectMenuSelect(obj_id self, obj_id player, int item) throws InterruptedException
    {
        if (item != OFFER && item != CANCEL)
            return SCRIPT_CONTINUE;
        Entry e = listing(self, player);
        if (!chose(e, self, player, item))
            return SCRIPT_CONTINUE;
        if (item == CANCEL)
        {
            Quote current = outpost_systems_trade.currentOffer(e.id, self, player);
            if (current != null && outpost_systems_trade.cancelOffer(e.id, self, player, current.revision))
            {
                tell(player, "Your current quote is cancelled.");
                if (isIdValid(current.buyer) && exists(current.buyer))
                {
                    String[] note = invitation(current.buyer, player);
                    if (note != null && self.toString().equals(note[1]) && Long.toString(current.revision).equals(note[3]))
                    {
                        utils.removeScriptVar(current.buyer, INVITATION);
                        tell(current.buyer, "The seller withdrew this price quote.");
                    }
                }
            }
            else
                tell(player, "There is no current quote to cancel.");
            return SCRIPT_CONTINUE;
        }
        obj_id buyer = customer(player);
        if (buyer == null)
        {
            tell(player, "Target a nearby player before quoting this item.");
            return SCRIPT_CONTINUE;
        }
        String prompt = "Quote this one item to " + getFirstName(buyer)
            + " in whole credits. A new quote replaces the prior offer. Both parties still need to confirm secure trade.";
        int page = numericInput(self, player, prompt, "Offer a price", "outpostPrice", 10);
        remember(e, self, player, page, "offer-price", buyer.toString());
        return SCRIPT_CONTINUE;
    }

    public int outpostPrice(obj_id self, dictionary data) throws InterruptedException
    {
        obj_id seller = data == null ? null : data.getObjId("player");
        Decision action = accepted(seller, data);
        Entry e = listing(self, seller);
        if (action == null || !action.matches(e, self) || !"offer-price".equals(action.action))
            return SCRIPT_CONTINUE;
        obj_id buyer = customer(seller);
        String input = sui.getInputBoxText(data);
        if (buyer == null || !buyer.toString().equals(action.context))
        {
            tell(seller, "The selected buyer changed or moved away. No new quote was issued.");
            return SCRIPT_CONTINUE;
        }
        if (input == null || !input.matches("0|[1-9][0-9]{0,9}") || Long.parseLong(input) > Integer.MAX_VALUE)
        {
            tell(seller, "Enter a whole credit amount from 0 to 2147483647.");
            return SCRIPT_CONTINUE;
        }
        Quote q = outpost_systems_trade.offer(e.id, self, seller, buyer, "credits", Integer.parseInt(input));
        if (q == null || !utils.setScriptVar(buyer, INVITATION, new String[]{seller.toString(), self.toString(),
            e.fingerprint, Long.toString(q.revision), Long.toString(q.expires)}))
        {
            if (q != null)
                outpost_systems_trade.cancelOffer(e.id, self, seller, q.revision);
            tell(seller, "No quote was delivered. Check trade eligibility and item custody.");
            return SCRIPT_CONTINUE;
        }
        tell(seller, "Price offered to " + getFirstName(buyer) + " for " + q.price + " credits.");
        tell(buyer, getFirstName(seller) + " offered you a price. Use Review offered price on that player to see the terms.");
        return SCRIPT_CONTINUE;
    }

    public int outpostReviewQuote(obj_id self, dictionary data) throws InterruptedException
    {
        if (data == null)
            return SCRIPT_CONTINUE;
        obj_id seller = data.getObjId("seller");
        obj_id buyer = data.getObjId("buyer");
        Entry e = listing(self, seller);
        if (e == null || !e.fingerprint.equals(data.getString("pin")))
            return SCRIPT_CONTINUE;
        String[] note = invitation(buyer, seller);
        Quote q = outpost_systems_trade.currentOffer(e.id, self, seller);
        if (note == null || q == null || !q.buyer.equals(buyer) || !self.toString().equals(note[1])
            || !e.fingerprint.equals(note[2]) || !note[3].equals(data.getString("revision"))
            || !Long.toString(q.revision).equals(note[3]))
        {
            if (note != null)
                tell(buyer, "This quote changed or expired. Ask the seller for a new quote.");
            return SCRIPT_CONTINUE;
        }
        String prompt = getFirstName(seller) + " offers one " + q.template + " for " + q.price
            + " credits. Item " + self + ". Expires " + getCalendarTimeStringGMT((int)(q.expires / 1000L))
            + " GMT.\nOK acknowledges the price only. Inspect the actual item and credits in secure trade.";
        int page = sui.msgbox(self, buyer, prompt, sui.OK_CANCEL, "Review offered price", "outpostPriceDecision");
        if (page >= 0)
            sui.setAssociateRange(buyer, page, seller);
        remember(e, self, buyer, page, "review-price", seller + "/" + q.revision + "/" + q.price);
        return SCRIPT_CONTINUE;
    }

    public int outpostPriceDecision(obj_id self, dictionary data) throws InterruptedException
    {
        obj_id buyer = data == null ? null : data.getObjId("player");
        Decision action = accepted(buyer, data);
        if (action == null || !"review-price".equals(action.action))
            return SCRIPT_CONTINUE;
        String[] terms = action.context.split("/", -1);
        if (terms.length != 3)
            return SCRIPT_CONTINUE;
        obj_id seller = obj_id.getObjId(Long.parseLong(terms[0]));
        Entry e = listing(self, seller);
        String[] note = invitation(buyer, seller);
        if (!action.matches(e, self) || note == null || !self.toString().equals(note[1])
            || !e.fingerprint.equals(note[2]) || !terms[1].equals(note[3]))
        {
            tell(buyer, "The offer changed or is out of reach. No agreement was recorded.");
            return SCRIPT_CONTINUE;
        }
        Quote q = outpost_systems_trade.economy(e.id, self, seller, buyer, "credits",
            Integer.parseInt(terms[2]), Long.parseLong(terms[1]));
        if (q == null)
            tell(buyer, "The quote is unavailable. Check your balance, distance and the current offer.");
        else
        {
            utils.removeScriptVar(buyer, INVITATION);
            String message = "Price acknowledged for " + q.price
                + " credits. Nothing moved. Verify the item and amount in secure trade.";
            tell(buyer, message);
            tell(seller, message);
        }
        return SCRIPT_CONTINUE;
    }
}
