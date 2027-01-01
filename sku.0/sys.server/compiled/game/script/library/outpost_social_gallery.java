package script.library;

import java.util.UUID;
import script.obj_id;
import script.library.outpost_release.Entry;
import script.library.outpost_social.Book;
import script.library.outpost_social_disclosure.DuelAction;
import script.library.outpost_social_screen.Form;

/** A local, opt-in feed. The arena holds no event history, combat packets or viewer list. */
public abstract class outpost_social_gallery extends outpost_social
{
    private static final String SESSION = "outpost.social.gallery.session";
    private static final String VIEW = "outpost.social.gallery.view";

    private static String session(Book b) throws InterruptedException
    {
        if (!utils.hasScriptVar(b.host, SESSION)) return null;
        String stamp = utils.getStringScriptVar(b.host, SESSION);
        return stamp != null && stamp.startsWith(b.rule.fingerprint + "/") ? stamp : null;
    }

    private static boolean watching(obj_id player, String stamp) throws InterruptedException
    {
        return stamp != null && playerHere(player) && player.isAuthoritative()
            && utils.hasScriptVar(player, VIEW) && stamp.equals(utils.getStringScriptVar(player, VIEW));
    }

    private static boolean available(Book b, obj_id player)
    {
        return b.now >= b.amount("starts") && b.now < b.amount("ends") && b.here(player)
            && player.isAuthoritative() && outpost_social_disclosure.balcony(b, player);
    }

    static void choices(Book b, obj_id player, Form f) throws InterruptedException
    {
        if (!available(b, player))
        {
            f.prompt = "The duel feed is available only at the balcony during the scheduled match.";
            return;
        }
        if (watching(player, session(b)))
        {
            f.prompt = "Watching the duel. Updates stop when you leave the balcony or the match ends.";
            f.choice("Stop watching", "leave");
        }
        else
        {
            f.prompt = "Receive brief duel updates while both fighters are visible. "
                + "Watching clears any look-at lock on the fighters. Stay on the balcony near this board.";
            f.choice("Watch this match", "watch");
        }
    }

    static void leave(Book b, obj_id player) throws InterruptedException
    {
        String stamp = session(b);
        if (stamp != null && live(player) && player.isAuthoritative() && utils.hasScriptVar(player, VIEW)
            && stamp.equals(utils.getStringScriptVar(player, VIEW))) utils.removeScriptVar(player, VIEW);
    }

    static void stopFeed(obj_id host) throws InterruptedException
    {
        utils.removeScriptVar(host, SESSION);
    }

    static void reply(Book b, obj_id player, String action) throws InterruptedException
    {
        if ("leave".equals(action))
        {
            leave(b, player);
            sendSystemMessage(player, "Duel updates stopped.", null);
            return;
        }
        check("watch".equals(action) && available(b, player), "Outside the spectator area or time");
        String stamp = session(b);
        if (stamp == null)
        {
            stamp = b.rule.fingerprint + "/" + UUID.randomUUID();
            check(utils.setScriptVar(b.host, SESSION, stamp), "Unable to open gallery");
        }
        outpost_social_disclosure.allowGalleryTarget(b.rule.id, b.host, player, getIntendedTarget(player));
        check(!targeting(b, player) && utils.setScriptVar(player, VIEW, stamp), "Clear your target first");
        sendSystemMessage(player, "Duel updates enabled when both fighters are visible.", null);
    }

    private static boolean targeting(Book b, obj_id player)
    {
        obj_id left = b.subject("left"), right = b.subject("right");
        obj_id intended = getIntendedTarget(player), prior = getLookAtTarget(player);
        return left.equals(intended) || right.equals(intended) || left.equals(prior) || right.equals(prior);
    }

    static boolean maintain(Book b) throws InterruptedException
    {
        String stamp = session(b);
        if (stamp == null) return false;
        boolean occupied = false;
        obj_id[] people = getPlayerCreaturesInRange(b.host, INTERACTION);
        if (people != null)
            for (obj_id player : people)
            {
                if (!watching(player, stamp)) continue;
                if (!available(b, player))
                {
                    leave(b, player);
                    continue;
                }
                occupied = true;
                if (targeting(b, player))
                    outpost_social_disclosure.allowGalleryTarget(b.rule.id, b.host, player, getIntendedTarget(player));
            }
        if (!occupied) stopFeed(b.host);
        return occupied;
    }

    /** Only resolved, ordinary attack results. Unknown or non-attack results produce no message. */
    private static DuelAction action(int result)
    {
        switch (result)
        {
            case COMBAT_RESULT_BLOCK:
            case COMBAT_RESULT_LIGHTSABER_BLOCK: return DuelAction.BLOCK;
            case COMBAT_RESULT_EVADE: return DuelAction.EVADE;
            case COMBAT_RESULT_MISS:
            case COMBAT_RESULT_HIT: return DuelAction.ATTACK;
            default: return null;
        }
    }

    protected static void defend(obj_id defender, obj_id attacker, int result) throws InterruptedException
    {
        DuelAction event = action(result);
        if (event == null || !playerHere(defender) || !playerHere(attacker) || !attacker.isAuthoritative()
            || !hasObjVar(defender, "outpost.social.gallery.entry") || !hasObjVar(defender, "outpost.social.gallery.host"))
            return;
        obj_id host = getObjIdObjVar(defender, "outpost.social.gallery.host");
        if (!live(host) || !host.isAuthoritative() || !utils.hasScriptVar(host, SESSION)) return;
        Entry e = outpost_extension.require(getStringObjVar(defender, "outpost.social.gallery.entry"), "M359");
        Book b = Book.duelListener(e, host, defender);
        String stamp = session(b);
        if (stamp == null || !attacker.equals(b.subject(defender.equals(b.subject("left")) ? "right" : "left"))
            || !hasScript(attacker, "outpost.systems.social_gallery")
            || !hasObjVar(attacker, "outpost.social.gallery.entry")
            || !e.id.equals(getStringObjVar(attacker, "outpost.social.gallery.entry"))
            || !hasObjVar(attacker, "outpost.social.gallery.host")
            || !host.equals(getObjIdObjVar(attacker, "outpost.social.gallery.host"))) return;
        b.calendar();
        obj_id[] people = getPlayerCreaturesInRange(host, INTERACTION);
        if (people == null) return;
        for (obj_id viewer : people)
        {
            if (!watching(viewer, stamp) || !available(b, viewer) || targeting(b, viewer)) continue;
            DuelAction visible = outpost_social_disclosure.projection(b, viewer, event);
            if (visible == null) continue;
            switch (visible)
            {
                case ATTACK: sendSystemMessage(viewer, "Duel · Attack", null); break;
                case BLOCK: sendSystemMessage(viewer, "Duel · Block", null); break;
                case EVADE: sendSystemMessage(viewer, "Duel · Evade", null); break;
                default: break;
            }
        }
    }
}
