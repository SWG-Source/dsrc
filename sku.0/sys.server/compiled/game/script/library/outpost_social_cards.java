package script.library;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import script.dictionary;
import script.menu_info;
import script.obj_id;
import script.library.outpost_social.Book;
import script.library.outpost_social_consent.Introduction;
import script.library.outpost_social_screen.Form;
import static script.library.outpost_social.check;
import static script.library.outpost_social_consent.canIntroduce;

/** Only the author and one explicitly chosen recipient can see the text. No public profile is changed. */
public abstract class outpost_social_cards extends outpost_social_personal
{
    private static String fields(String pronouns, String bio)
    {
        return (pronouns == null ? "" : "\nPronouns · " + pronouns)
            + (bio == null ? "" : "\nBiography · " + bio);
    }

    private static void nearbyPeople(Book b, int start) throws InterruptedException
    {
        Form f = new Form();
        obj_id[] players = getPlayerCreaturesInRange(b.host, INTERACTION);
        List<obj_id> eligible = new ArrayList<>();
        if (players != null)
            for (obj_id actor : players)
                if (canIntroduce(b, actor)) eligible.add(actor);
        eligible.sort(Comparator.comparingLong(actor -> actor.getValue()));
        f.prompt = eligible.isEmpty() ? "Find another visible player nearby to offer a private introduction."
            : "Choose who may accept your introduction. They will see the field names before the text.";
        int rows = utils.getIntConfigSetting("GameServer", "suiListLimit");
        int size = (rows == 0 ? sui.MAX_ARRAY_SIZE : rows) - 2;
        check(size > 0, "The server cannot display a list of recipients");
        if (start >= eligible.size()) start = 0;
        int end = Math.min(eligible.size(), start + size);
        if (start > 0) f.choice("Previous players", "page\t" + Math.max(0, start - size));
        for (int i = start; i < end; i++)
        {
            obj_id actor = eligible.get(i);
            f.choice(getPlayerName(actor), "choose\t" + identity(actor));
        }
        if (end < eligible.size()) f.choice("More players", "page\t" + end);
        display(b, CARD, b.host, f, false);
    }

    protected static void editCard(obj_id author, dictionary data) throws InterruptedException
    {
        Book b = fromBadge(author, data, CARD);
        if (b == null) return;
        expireCard(author, null, false);
        b = open(author, CARD);
        if (!b.has("recipient"))
        {
            nearbyPeople(b, 0);
            return;
        }
        Form f = new Form();
        obj_id recipient = b.who("recipient");
        f.prompt = (b.has("accepted") ? "Accepted" : "Offered") + " · "
            + (canIntroduce(b, recipient) ? getPlayerName(recipient) : "recipient unavailable")
            + "\nUntil " + getCalendarTimeStringGMT((int)b.num("until")) + " GMT."
            + fields(b.rows.get("pronouns"), b.rows.get("bio"))
            + "\nWithdraw the card before offering new text.";
        if (b.has("bio") && b.has("pronouns"))
        {
            f.choice("Withdraw biography", "withdraw-bio");
            f.choice("Withdraw pronouns", "withdraw-pronouns");
        }
        f.choice("Withdraw the entire introduction", "withdraw-all");
        display(b, CARD, author, f, false);
    }

    private static boolean addressed(Book b, obj_id player)
    {
        return b.is("recipient", player) && b.alive("until") && canIntroduce(b, player);
    }

    protected static void cardMenu(obj_id author, obj_id player, menu_info menu) throws InterruptedException
    {
        Book b = open(author, CARD);
        if (addressed(b, player))
            offerMenu(b.rule, author, player, menu, CARD, b.has("accepted") ? "Read introduction" : "Review introduction");
    }

    protected static void viewCard(obj_id author, obj_id player) throws InterruptedException
    {
        Book b = open(author, CARD);
        if (chose(b.rule, author, player, CARD) && addressed(b, player)) showCard(b, player);
    }

    private static void showCard(Book b, obj_id player) throws InterruptedException
    {
        check(addressed(b, player), "That card is no longer available");
        Form f = new Form();
        String author = getPlayerName(b.host);
        if (b.has("accepted"))
        {
            Introduction accepted = outpost_social_consent.readCard(b.rule.id, b.host, player);
            check(accepted != null && accepted.revision == b.version, "The author changed the card");
            f.prompt = author + fields(accepted.pronouns, accepted.biography);
        }
        else
        {
            String offered = b.has("bio") ? (b.has("pronouns") ? "pronouns and a biography" : "a biography") : "pronouns";
            f.prompt = author + " offers " + offered + " until " + getCalendarTimeStringGMT((int)b.num("until"))
                + " GMT. Accept to read just this introduction.";
            f.choice("Accept and read", "accept");
            f.choice("Decline and discard", "decline");
        }
        display(b, CARD, player, f, false);
    }

    protected static void cardResponse(obj_id author, dictionary data) throws InterruptedException
    {
        Book b = open(author, CARD);
        String command = take(b, CARD, data);
        if (command == null) return;
        obj_id viewer = sui.getPlayerId(data);
        if (!author.equals(viewer))
        {
            boolean accept = "accept".equals(command);
            check(addressed(b, viewer) && (accept || "decline".equals(command)), "Introduction unavailable");
            outpost_social_consent.answerCard(b.rule.id, author, viewer, b.version, accept);
            closeViews(author, CARD);
            b = open(author, CARD);
            heartbeat(b, CARD);
            if (accept) showCard(b, viewer);
            return;
        }
        if (command.startsWith("withdraw-"))
        {
            check(b.has("recipient"), "Introduction was already withdrawn");
            outpost_social_consent.withdrawCard(b.rule.id, author, b.version, !"withdraw-pronouns".equals(command),
                !"withdraw-bio".equals(command));
            closeViews(author, CARD);
            heartbeat(open(author, CARD), CARD);
            tell(author, "That text has been withdrawn.");
            return;
        }

        // Drafts live only inside the author's pending server-side SUI receipt. Plain text excludes tabs.
        String[] part = command.split("\t", -1);
        check(!b.has("recipient") && part.length >= 2, "Finish the current introduction first");
        if ("page".equals(part[0]))
        {
            nearbyPeople(b, Integer.parseInt(part[1]));
            return;
        }
        obj_id recipient = outpost_social.object(part[1]);
        check(canIntroduce(b, recipient), "Recipient must still be nearby");
        String name = getPlayerName(recipient);
        Form f = new Form();
        boolean input = false;
        switch (part[0])
        {
            case "choose":
                f.prompt = "What would you like to offer " + name + "?";
                f.choice("Pronouns only", "pronouns\t" + part[1]);
                f.choice("Biography only", "bio\t" + part[1] + "\t");
                f.choice("Both fields", "both\t" + part[1]);
                break;
            case "pronouns":
            case "both":
                input = true;
                f.prompt = "Write your pronouns for " + name + ". You can review before offering.";
                f.choice("", ("both".equals(part[0]) ? "next" : "review-p") + "\t" + part[1]);
                break;
            case "next":
            case "bio":
                input = true;
                f.prompt = "Write a short biography for " + name + ". You can review before offering.";
                f.choice("", "review-b\t" + part[1] + "\t" + ("next".equals(part[0]) ? entered(data) : ""));
                break;
            case "review-p":
            case "review-b":
                String pronouns = "review-p".equals(part[0]) ? entered(data) : part[2];
                String biography = "review-b".equals(part[0]) ? entered(data) : "";
                f.prompt = "Review your private introduction for " + name + "."
                    + fields(pronouns.isEmpty() ? null : pronouns, biography.isEmpty() ? null : biography)
                    + "\nThey may remember or copy anything they read.";
                f.choice("Offer to " + name, "offer\t" + part[1] + "\t" + pronouns + "\t" + biography);
                break;
            case "offer":
                outpost_social_consent.introduce(b.rule.id, author, recipient, part[2].isEmpty() ? null : part[2],
                    part[3].isEmpty() ? null : part[3]);
                heartbeat(open(author, CARD), CARD);
                tell(recipient, getPlayerName(author) + " offers a private introduction. Use their radial menu to review.");
                tell(author, "Introduction offered. Use your badge to withdraw either field.");
                return;
            default: return;
        }
        display(b, CARD, author, f, input);
    }

    private static String entered(dictionary data) throws InterruptedException
    {
        String text = outpost_social.plain(sui.getInputBoxText(data));
        check(text.length() <= sui.MAX_INPUT_LENGTH && text.indexOf(0x2028) < 0 && text.indexOf(0x2029) < 0,
            "Write one short line");
        return text;
    }

    protected static void expireCard(obj_id host, dictionary wake, boolean end) throws InterruptedException
    {
        if (wake != null && !woke(host, CARD, wake)) return;
        if (end) closeViews(host, CARD);
        Book b = open(host, CARD);
        if (b.has("recipient"))
        {
            if (end || !b.alive("until"))
            {
                closeViews(host, CARD);
                b.rows.clear();
                b.commit();
                b = open(host, CARD);
            }
            else if (!canIntroduce(b, b.who("recipient"))) dismiss(host, CARD, false);
        }
        heartbeat(b, CARD);
    }
}
