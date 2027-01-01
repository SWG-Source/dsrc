package script.library;

import script.obj_id;
import script.library.outpost_release.Entry;
import script.library.outpost_social_disclosure.SalonOffer;

/** M059. One local, enrolled designer and one customer using the stock image-design window. */
public final class outpost_social_salon extends outpost_social
{
    private outpost_social_salon() {}

    public static final String ROUTE = "outpost.social.salon.entry";
    public static final String SESSION = "outpost.social.salon.session";
    private static final String RESPONSE = "systems.image_designer.image_designer_response";
    private static final String CANCEL = "systems.image_designer.image_designer_cancel";
    private static final int RULE = 0, PIN = 1, PERSON = 2, ROOM = 3, GROUP = 4, OFFERED = 5, STARTED = 6, QUOTE = 7;

    private static String room(obj_id terminal)
    {
        return isIdValid(terminal) ? identity(terminal) : "none";
    }

    private static obj_id participants(Book b, obj_id customer, obj_id terminal) throws InterruptedException
    {
        obj_id designer = b.host;
        check(hasObjVar(designer, ROUTE) && b.rule.id.equals(getStringObjVar(designer, ROUTE))
            && !designer.equals(customer) && playerHere(designer) && playerHere(customer)
            && customer.isAuthoritative() && hasCommand(designer, "imagedesign")
            && nearby(customer, designer, script.systems.image_designer.image_designer_response.IMAGE_DESIGN_RANGE)
            && canSee(designer, customer), "Return to the enrolled designer");
        obj_id group = getGroupObject(designer);
        check(grouped(group, customer) && grouped(group, designer), "Stay grouped for the consultation");
        if (isIdValid(terminal))
            check(live(terminal) && hasObjVar(terminal, "salon") && terminal.equals(getTopMostContainer(designer))
                && terminal.equals(getTopMostContainer(customer)), "Return to the original salon");
        return group;
    }

    private static void saveSession(Book b, String[] state) throws InterruptedException
    {
        check(utils.setScriptVar(b.host, SESSION, state), "The salon could not retain this session");
    }

    public static void beginSalon(String id, obj_id designer, obj_id customer, obj_id terminal)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M059");
        Book b = new Book(e, designer, "seconds");
        obj_id group = participants(b, customer, terminal);
        check(!hasScript(designer, RESPONSE), "Finish your current consultation");
        if (b.has("quote"))
            check(outpost_social_disclosure.retractSalon(id, designer, designer, b.num("quote")),
                "The earlier proposal is still open");
        saveSession(b, new String[]{id, e.fingerprint, identity(customer), room(terminal), identity(group), "0", "0", "0"});
    }

    private static String[] current(Book b, obj_id customer, obj_id terminal, int started) throws InterruptedException
    {
        obj_id group = participants(b, customer, terminal);
        obj_id designer = b.host;
        check(started > 0 && hasScript(designer, RESPONSE) && hasScript(customer, CANCEL)
            && utils.hasScriptVar(designer, SESSION)
            && utils.hasScriptVar(designer, "image_designer.linkdeath")
            && customer.equals(utils.getObjIdScriptVar(designer, "image_designer.linkdeath"))
            && utils.hasScriptVar(customer, "image_designer.confirm")
            && customer.equals(utils.getObjIdScriptVar(customer, "image_designer.confirm")),
            "The consultation ended");
        String[] state = utils.getStringArrayScriptVar(designer, SESSION);
        check(state != null && state.length == 8 && b.rule.id.equals(state[RULE]) && b.rule.fingerprint.equals(state[PIN])
            && identity(customer).equals(state[PERSON]) && room(terminal).equals(state[ROOM])
            && identity(group).equals(state[GROUP]) && (state[STARTED].equals("0") || natural(state[STARTED]) == started)
            && natural(state[QUOTE]) == b.numOr("quote", 0), "The proposal changed");
        state[STARTED] = Integer.toString(started);
        return state;
    }

    /** Only the native controller can identify the owner of one incoming choice.
     * Price edits belong to the recipient. Designer commits carry a display copy of that price.
     */
    public static boolean observeSalon(String id, obj_id designer, obj_id customer, obj_id terminal,
        int started, int kind, boolean newHair, String hair, String customization, int fee, int paid, boolean accepted,
        String[] morphKeys, float[] morphValues, String[] colorKeys, int[] colorValues, String holo, obj_id actor)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M059");
        Book b = new Book(e, designer, "seconds");
        String[] state = current(b, customer, terminal, started);
        check(designer.equals(actor) || customer.equals(actor), "Not in this session");
        if (!accepted)
        {
            // An accepted designer closes the stock window. Any subsequent edit
            // retires that proposal and requires a new consultation.
            if (b.has("quote"))
            {
                outpost_social_disclosure.retractSalon(id, designer, actor, b.num("quote"));
                return false;
            }
            if (customer.equals(actor))
            {
                check(paid >= 0, "Invalid customer offer");
                state[OFFERED] = Integer.toString(paid);
            }
            saveSession(b, state);
            return true;
        }
        int offered = Integer.parseInt(state[OFFERED]);
        if (customer.equals(actor) && paid != offered) return false;
        SalonOffer snapshot = new SalonOffer(designer, customer, terminal, started, kind, newHair, hair, customization,
            fee, offered, morphKeys, morphValues, colorKeys, colorValues, holo);
        if (designer.equals(actor))
        {
            // A mirrored packet must never replace the quote or extend its life.
            if (b.has("quote")) return b.alive("until") && b.witnessed("quote") && b.matches("digest", snapshot.digest);
            long quote = outpost_social_disclosure.quoteSalon(id, designer, snapshot);
            state[QUOTE] = Long.toString(quote);
            saveSession(b, state);
            return true;
        }
        return b.has("quote") && !b.has("approved")
            && outpost_social_disclosure.reviewSalon(id, designer, customer, b.num("quote"), snapshot, true);
    }

    /** Synchronous gate inside OnImageDesignValidate after stock validation and before the first mutation. */
    public static boolean finalizeSalon(String id, obj_id designer, obj_id customer, obj_id terminal, int started,
        int kind, boolean newHair, String hair, String customization, int fee, int paid, boolean accepted,
        String[] morphKeys, float[] morphValues, String[] colorKeys, int[] colorValues, String holo)
        throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M059");
        Book b = new Book(e, designer, "seconds");
        String[] state = current(b, customer, terminal, started);
        if (!accepted || !b.has("approved") || Integer.parseInt(state[OFFERED]) != paid
            || (long)getCashBalance(customer) + getBankBalance(customer) < paid) return false;
        SalonOffer snapshot = new SalonOffer(designer, customer, terminal, started, kind, newHair, hair, customization,
            fee, paid, morphKeys, morphValues, colorKeys, colorValues, holo);
        return outpost_social_disclosure.consumeSalon(id, designer, b.num("quote"), snapshot, true);
    }

    /** A detach, cancel, logout or reload can revoke only the current designer's own pending quote. */
    public static void endSalon(String id, obj_id designer) throws InterruptedException
    {
        Entry e = outpost_extension.require(id, "M059");
        Book b = new Book(e, designer, "seconds");
        if (!utils.hasScriptVar(designer, SESSION)) return;
        String[] state = utils.getStringArrayScriptVar(designer, SESSION);
        if (state != null && state.length == 8 && id.equals(state[RULE]) && e.fingerprint.equals(state[PIN])
            && b.has("quote")) outpost_social_disclosure.retractSalon(id, designer, designer, b.num("quote"));
    }
}
