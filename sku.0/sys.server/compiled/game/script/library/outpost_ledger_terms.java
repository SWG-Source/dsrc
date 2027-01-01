package script.library;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import script.obj_id;
import script.library.outpost_release.Entry;

import static script.library.outpost_ledger.need;

/** Canonical operator terms. Keep the authoring reader and Ledger.md together. */
final class outpost_ledger_terms
{
    private static String grammar(String feature)
    {
        switch (feature)
        {
            case "M005": return "artist:o print:t limit:n price:n";
            case "M017": return "switch:t lamp:t limit:n";
            case "M033": return "pack:t pool:t+";
            case "M035": return "card:t gate:t until:n";
            case "M036": return "fossil:t slot:k";
            case "M040": return "relic:t duration:n";
            case "M062": return "slots:k+ wearables:t+";
            case "M064": return "robe:t slot:k until:n";
            case "M072": return "weapon:t prey:t";
            case "M087": return "cell:k cellType:t slots:k+ sensors:t+ draw:n+ capacity:n";
            case "M098": return "batch:t lifetime:n fresh:k sour:k";
            case "M124": return "duration:n limit:n";
            case "M134": return "egg:t beast:t enzymes:t+ colors:z+ traits:k+";
            case "M164": return "metal:o units:n support:t pieces:n arch:t";
            case "M187": return "lot:t minimum:n close:n";
            case "M188": return "steel:o units:n price:n close:n";
            case "M190": return "offer:t exchange:t limit:n";
            case "M198": return "limit:n fee:n";
            case "M204": return "room:o period:n terms:n rent:n";
            case "M271": return "slot:k duration:n";
            case "M272": return "rifle:t limit:n";
            case "M404": return "device:o resource:o crawler:t factory:t";
            case "M408": return "station:t baton:t legs:n";
            case "M430": return "chassis:k slots:z+ parts:t+ originals:k+ space:n+";
            case "M468": return "ports:o+ seats:o+ fares:n+";
            default: throw new IllegalArgumentException("Unknown ledger operation.");
        }
    }

    private final Map<String,String[]> fields = new HashMap<>();

    outpost_ledger_terms(Entry entry) throws InterruptedException
    {
        String feature = entry.value("feature");
        String[] spec = grammar(feature).split(" ");
        String[] lines = outpost_extension.configurationText(entry).split("\n", -1);
        need(lines.length == spec.length + 2 && lines[0].equals(feature) && lines[lines.length-1].isEmpty(),
            "Use the approved LF-terminated policy for " + feature + ".");
        for (int i = 0; i < spec.length; i++)
        {
            String[] column = spec[i].split(":");
            String key = column[0], kind = column[1];
            String line = lines[i+1];
            need(line.startsWith(key + "="), "Expected " + key + " in the approved policy.");
            String[] values = line.substring(key.length() + 1).split(",", -1);
            need(values.length <= (kind.endsWith("+") ? 24 : 1), "Too many values for " + key + ".");
            for (String item : values)
            {
                boolean valid;
                switch (kind.charAt(0))
                {
                    case 't': valid = item.length() <= 259 && item.matches("object/(?:[a-z0-9_]+/)+[a-z0-9_]+\\.iff"); break;
                    case 'k': valid = item.matches("[a-z][a-z0-9_]{0,62}"); break;
                    case 'o': valid = item.matches("[1-9][0-9]{0,18}") && Long.parseLong(item) > 0; break;
                    case 'n': valid = item.matches("[1-9][0-9]{0,9}") && Integer.parseInt(item) > 0; break;
                    case 'z': valid = item.matches("0|[1-9][0-9]{0,8}"); break;
                    default: valid = false;
                }
                need(valid, "Invalid " + key + " in the signed ledger policy.");
            }
            if ("slots".equals(key) || "pool".equals(key) || "traits".equals(key) || "seats".equals(key))
                need(new HashSet<>(Arrays.asList(values)).size() == values.length, "Duplicate " + key + " in the policy.");
            fields.put(key, values);
        }
        switch (feature)
        {
            case "M005": need(num("limit") <= 32, "Use a run of up to 32 prints per register."); break;
            case "M017": need(num("limit") <= 24, "A switch supports up to 24 fixtures."); break;
            case "M033": need(list("pool").length >= 3, "A pack needs three different pilot cards."); break;
            case "M062": parallel("slots", "wearables"); break;
            case "M087":
                parallel("slots", "sensors");
                parallel("slots", "draw");
                need(!Arrays.asList(list("slots")).contains(value("cell")), "The cell must have its own slot.");
                break;
            case "M098": need(!value("fresh").equals(value("sour")), "Use distinct milk recipes."); break;
            case "M134":
                parallel("enzymes", "colors");
                need("object/tangible/item/beast/bm_egg.iff".equals(value("egg")) &&
                    value("beast").startsWith("object/intangible/beast/"),
                    "Choose the original incubation egg and beast control device.");
                String[] colors = list("colors");
                need(colors.length == 4 * (incubator.SESSIONS_TO_HATCH - 1), "Use all four slots of each session.");
                for (int i = 3; i < colors.length; i += 4)
                    need("0".equals(colors[i]), "Use zero for the uncolored skill enzyme.");
                for (String trait : list("traits"))
                    need(Arrays.asList("aggression", "beastial_resilience", "cunning", "hunters_instinct",
                        "intelligence", "survival").contains(trait), "Use actual incubation trait names.");
                break;
            case "M188": outpost_ledger.cost(num("units"), num("price")); break;
            case "M198": need((long)num("fee") + num("limit") <= Integer.MAX_VALUE, "Transfer including fee is too large."); break;
            case "M204": outpost_ledger.cost(num("period"), num("terms")); outpost_ledger.cost(num("rent"), num("terms")); break;
            case "M430":
                parallel("slots", "parts"); parallel("slots", "originals"); parallel("slots", "space");
                for (String slot : list("slots"))
                    need(Integer.parseInt(slot) <= script.base_class.ship_chassis_slot_type.SCST_booster,
                        "Choose reactor through booster slots only.");
                break;
            case "M468":
                parallel("seats", "fares");
                need(list("ports").length == list("seats").length + 1 && list("fares").length >= 2, "One more stop than flight legs is required.");
                long total = 0;
                for (String fare : list("fares")) total += Integer.parseInt(fare);
                need(total <= Integer.MAX_VALUE, "The through fare is too large.");
                break;
            default: break;
        }
    }

    private void parallel(String a, String b)
    {
        need(list(a).length == list(b).length, "Provide matching lists of " + a + " and " + b + ".");
    }

    String[] list(String key) { return fields.get(key).clone(); }
    String value(String key) { return fields.get(key)[0]; }
    int num(String key) { return Integer.parseInt(value(key)); }
    obj_id object(String key) { return outpost_ledger.ref(value(key)); }
}
