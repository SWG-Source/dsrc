package script.library;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import script.location;
import script.obj_id;
import script.region;
import script.resource_density;
import script.library.outpost_geography_ecology.Habitat;
import script.library.outpost_geography_ecology.HabitatConsumer;
import script.library.outpost_geography_ecology.HabitatProvider;
import script.library.outpost_geography_ecology.HabitatReading;
import script.library.outpost_geography_ecology.HabitatSite;
import script.library.outpost_release.Entry;

/**
 * One live survey at an enrolled exterior marker. Each installed product owns
 * its own assignment table. No calculated weights are copied into these rows.
 * Use immutable table directories and keep the existing world deployment
 * barrier through installation, readback and admission. No actor-supplied data.
 */
public final class outpost_geography_habitat extends outpost_geography_data
{
    private outpost_geography_habitat() {}

    private static final String SCRIPT = "outpost.world.geography_habitat";
    private static final String SELECTOR = "outpost.geography.habitat";
    private static final String PHASE = "outpost.world.phase";
    private static final String[] TABLES = {"moisture","material","vegetation","spawns","resources"};
    private static final String SITE = "station scene phase revision x_cm z_cm moisture_bp altitude_cm";
    private static final String PRODUCT = SITE + " primary blend";
    private static final String[] COLUMNS = {
        SITE, PRODUCT+" surface", PRODUCT+" radius_cm appearance",
        PRODUCT+" radius_cm region mobile creature", PRODUCT+" resource minimum_bp maximum_bp"
    };
    // Basic DataTableColumnType::DT_String in the pinned native table reader.
    private static final int STRING_COLUMN = 2;
    private static final int MAX_RANGE_CM = 6400;

    /** Old threshold-only releases have no station. Call only for the
     * additional survey record after consuming the habitat ranges. */
    static String[] manifest(Policy p)
    {
        String[] plan=p.read("survey",7);
        label(plan[0]);
        checkGeo(!plan[0].matches("con|prn|aux|nul|com[1-9]|lpt[1-9]"),"Reserved survey directory name");
        whole(plan[1],1,64);
        Set<String> distinct=new HashSet<>();
        for (int i=2;i<plan.length;i++)
            checkGeo(plan[i].matches("[a-f0-9]{64}") && distinct.add(plan[i]),
                "Each service needs its own survey table digest");
        checkGeo("public".equals(p.base.value("discovery")) && p.base.list("objects").length>0
            && p.base.list("spawns").length>0,"Select a public world with marker and wildlife templates");
        return plan;
    }

    private static String[][] table(String path, int service, int count, String digest)
    {
        String[] fields=COLUMNS[service].split(" ");
        checkGeo(dataTableGetNumRows(path)==count && dataTableGetNumColumns(path)==fields.length
            && Arrays.equals(fields,dataTableGetColumnNames(path)), "Missing or incomplete "+TABLES[service]+" inventory");
        String[][] records=new String[count][fields.length];
        StringBuilder canonical=new StringBuilder(String.join("\t",fields)).append('\n');
        for (int i=0;i<fields.length;i++)
        {
            if (i>0) canonical.append('\t');
            canonical.append('s');
            checkGeo(dataTableGetColumnType(path,fields[i])==STRING_COLUMN,"Use string columns for survey evidence");
            String[] values=dataTableGetStringColumn(path,fields[i]);
            checkGeo(values!=null && values.length==count,"Incomplete native survey column");
            for (int r=0;r<count;r++)
            {
                String value=values[r];
                checkGeo(value!=null && !value.isEmpty() && value.length()<=2048,"Missing or oversized survey field");
                for (int k=0;k<value.length();k++)
                    checkGeo(value.charAt(k)>=33 && value.charAt(k)<=126,"Invalid survey cell");
                records[r][i]=value;
            }
        }
        canonical.append('\n');
        for (String[] row : records)
        {
            canonical.append(String.join("\t",row)).append('\n');
            checkGeo(canonical.length()<=FILE_LIMIT,"Split the habitat inventory by deployment");
        }
        checkGeo(digest.equals(hashText(canonical.toString())), "Unreviewed "+TABLES[service]+" inventory");
        return records;
    }

    private static int radius(String value) { return (int)whole(value,1,MAX_RANGE_CM); }

    private static void validateProduct(Policy p, int service, String[] row)
    {
        switch (service)
        {
            case 1:
                checkGeo(row[10].length()<=259 && row[10].matches("(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_-]+\\.iff"),
                    "Select the installed terrain surface template");
                break;
            case 2:
                radius(row[10]);
                checkGeo(row[11].length()<=259 && row[11].matches("(?:[A-Za-z0-9_-]+/)*[A-Za-z0-9_-]+\\.[A-Za-z0-9_]+"),
                    "Select the loaded collidable appearance");
                break;
            case 3:
                radius(row[10]);
                checkGeo(row[11].matches("[A-Za-z0-9_:@.-]{1,128}") && among(p.base.list("spawns"),row[12])
                    && row[13].matches("[A-Za-z0-9_-]{1,128}"),"Select an approved wildlife assignment");
                break;
            case 4:
                checkGeo(row[10].matches("[A-Za-z0-9_-]{1,128}") && units(row[11])>0 && units(row[11])<=units(row[12]),
                    "Set a positive, ordered concentration band for this resource class");
                break;
            default:
                throw new IllegalArgumentException("Unknown habitat product");
        }
    }

    private static int[] weights(String[] names, String blend)
    {
        String[] pairs=blend.split(",",-1);
        checkGeo(pairs.length==names.length,"Record the weight of every habitat");
        int[] result=new int[names.length];
        int total=0;
        for (int i=0;i<names.length;i++)
        {
            String prefix=names[i]+"=";
            checkGeo(pairs[i].startsWith(prefix),"Habitat assignments are out of order");
            result[i]=units(pairs[i].substring(prefix.length()));
            total+=result[i];
        }
        checkGeo(total==SCALE,"Habitat weights must sum to one whole");
        return result;
    }

    /** Read all five native tables, in the same order every time. A station
     * cannot borrow another marker's assignments, even in the same phase. */
    private static final class Survey
    {
        final Policy p;
        final String[] names;
        final String[][] selected=new String[TABLES.length][];
        final int x,z;
        final long revision;

        Survey(Entry rule, obj_id station)
        {
            p=new Policy(rule);
            p.local();
            revision=rule.number("revision");
            checkGeo(revision>0,"Missing source revision");
            names=new String[p.count("habitats",1,64)];
            for (int i=0;i<names.length;i++)
            {
                String[] row=p.read("habitat",7);
                names[i]=label(row[0]);
                checkGeo((i==0 || names[i-1].compareTo(names[i])<0) && cm(row[1])<cm(row[2]) && cm(row[2])<cm(row[3])
                    && units(row[4])<units(row[5]) && units(row[5])<units(row[6]), "Invalid habitat ranges");
            }
            String[] plan=manifest(p);
            p.end();
            int count=(int)whole(plan[1],1,64);
            String directory="datatables/outpost/habitat/"+plan[0]+"/";
            String[][][] sources=new String[TABLES.length][][];
            for (int i=0;i<TABLES.length;i++)
                sources[i]=table(directory+TABLES[i]+".iff",i,count,plan[i+2]);

            String[] b=p.base.list("bounds");
            int west=cm(b[0]),south=cm(b[1]),east=cm(b[2]),north=cm(b[3]);
            long last=0;
            Set<String> occupied=new HashSet<>();
            for (int r=0;r<count;r++)
            {
                String[] site=sources[0][r];
                long marker=whole(site[0],1,Long.MAX_VALUE);
                int sx=cm(site[4]),sz=cm(site[5]);
                units(site[6]); cm(site[7]);
                checkGeo(marker>last && occupied.add(site[4]+"/"+site[5]) && site[1].equals(p.scene)
                    && site[2].equals(p.base.value("phase")) && site[3].equals(Long.toString(revision))
                    && centimetres(sx/100f)==sx && centimetres(sz/100f)==sz,
                    "Check the station order, world, coordinates, phase and revision");
                last=marker;
                for (int i=1;i<sources.length;i++)
                {
                    String[] row=sources[i][r];
                    for (int j=0;j<(i==1?site.length:10);j++)
                        checkGeo(row[j].equals(i==1?site[j]:sources[1][r][j]),
                            "The installed habitat readers disagree about this survey");
                    if (i==1)
                    {
                        checkGeo(among(names,row[8]),"Unknown primary habitat");
                        weights(names,row[9]);
                    }
                    validateProduct(p,i,row);
                }
                int reach=Math.max(radius(sources[2][r][10]),radius(sources[3][r][10]));
                checkGeo(sx-reach>=west && sx+reach<east && sz-reach>=south && sz+reach<north,
                    "Keep the full observation radius inside the signed region");
                if (station.getValue()==marker)
                    for (int i=0;i<sources.length;i++) selected[i]=sources[i][r];
            }
            checkGeo(selected[0]!=null,"This marker is outside the deployed survey");
            x=cm(selected[0][4]);
            z=cm(selected[0][5]);
        }

        location anchor(obj_id station)
        {
            location place=getLocation(station);
            checkGeo(place!=null && p.scene.equals(place.area) && !isIdValid(place.cell) &&
                centimetres(place.x)==x && centimetres(place.z)==z,"The station moved since the survey");
            return new location(x/100f,0f,z/100f,p.scene);
        }

        HabitatSite sample(String[] row)
        {
            return new HabitatSite(new location(cm(row[4])/100f,0f,cm(row[5])/100f,row[1]),
                row[2],whole(row[3],1,Long.MAX_VALUE),units(row[6]));
        }
    }

    private static void enrolled(Entry rule, obj_id station, obj_id player) throws InterruptedException
    {
        outpost_extension.authorize(rule,station);
        Entry world=outpost_extension.binding(rule);
        actorHere(player);
        checkGeo(geoHost(station) && isObjectPersisted(station) && isInWorldCell(station)
            && isInWorldCell(player) && !isMob(station) && !isSpaceScene()
            && hasScript(station,SCRIPT) && rule.id.equals(getStringObjVar(station,SELECTOR))
            && "public".equals(world.value("discovery"))
            && outpost_world.contains(world.id,station,getStringObjVar(station,PHASE),false)
            && outpost_systems.nearby(player,station,outpost_systems.INTERACTION) && canSee(player,station),
            "Use the enrolled station in the active world phase");
    }

    private static boolean namedRegion(location at, String name)
    {
        region[] current=getRegionsWithSpawnableAtPoint(at,regions.SPAWN_TRUE);
        if (current==null || current.length==0) current=getRegionsWithSpawnableAtPoint(at,regions.SPAWN_DEFAULT);
        if (current!=null)
            for (region value : current)
                if (value!=null && name.equals(value.getName())) return true;
        return false;
    }

    private static obj_id wildlife(Survey s, location at) throws InterruptedException
    {
        String[] row=s.selected[3];
        float distance=radius(row[10])/100f;
        checkGeo(namedRegion(at,row[11]),"Survey point outside the installed wildlife region");
        obj_id[] actors=getCreaturesInRange(at,distance);
        checkGeo(actors!=null,"No wildlife reading");
        obj_id found=null;
        double closest=(double)distance*distance;
        for (obj_id mob : actors)
        {
            // isMob also includes droids, humanoid NPCs and vehicles. Require
            // the live animal niche in addition to the approved species.
            if (!geoHost(mob) || !isMob(mob) || isPlayer(mob) || isDead(mob) || !isInWorldCell(mob)
                || !row[12].equals(getTemplateName(mob)) || !row[13].equals(getCreatureName(mob))
                || !ai_lib.isAnimal(mob)
                || isIdValid(getMaster(mob)) || isIdValid(getOwner(mob)) || pet_lib.isPet(mob) || beast_lib.isBeast(mob)
                || !outpost_world.contains(s.p.base.id,mob,s.p.base.value("phase"),true)) continue;
            location there=getLocation(mob);
            if (there==null || !namedRegion(there,row[11])) continue;
            double dx=(double)there.x-at.x, dy=(double)there.y-at.y, dz=(double)there.z-at.z;
            double squared=dx*dx+dy*dy+dz*dz;
            if (!Double.isFinite(squared) || squared>closest) continue;
            if (found==null || squared<closest || mob.getValue()<found.getValue())
            {
                found=mob;
                closest=squared;
            }
        }
        checkGeo(found!=null,"No live wild creature of the approved kind near the marker");
        return found;
    }

    private static final class Deposit
    {
        final obj_id type;
        final float concentration;

        Deposit(String[] row, location at)
        {
            // The native service returns non-depleted pools. Its search
            // includes descendants, so match the immediate class explicitly.
            resource_density[] pools=requestResourceList(at,0f,1f,row[10]);
            checkGeo(pools!=null,"No active resource service for this site");
            obj_id selected=null;
            float highest=0f;
            for (resource_density pool : pools)
            {
                checkGeo(pool!=null && isIdValid(pool.getResourceType()) && Float.isFinite(pool.getDensity())
                    && pool.getDensity()>=0f && pool.getDensity()<=1f,"Incomplete resource observation");
                obj_id id=pool.getResourceType();
                if (!row[10].equals(getResourceClass(id))) continue;
                if (selected==null || pool.getDensity()>highest ||
                    (pool.getDensity()==highest && id.getValue()<selected.getValue()))
                {
                    selected=id;
                    highest=pool.getDensity();
                }
            }
            checkGeo(selected!=null && highest>=units(row[11])/(float)SCALE && highest<=units(row[12])/(float)SCALE,
                "The current resource pool is outside the approved band");
            type=selected;
            concentration=highest;
        }
    }

    private static final class Sensors implements HabitatProvider
    {
        final Survey survey;
        final obj_id station,player;
        final Entry rule;
        location at;
        String[] terrain;
        obj_id animal;
        Deposit deposit;

        Sensors(Entry e, obj_id marker, obj_id actor)
        {
            rule=e;
            station=marker;
            player=actor;
            survey=new Survey(e,marker);
        }

        private String[] terrainAtMarker()
        {
            String[] observed;
            try { observed=outpostHabitat(at.x,at.z,radius(survey.selected[2][10])/100f); }
            catch (UnsatisfiedLinkError missing)
            {
                throw new IllegalArgumentException("Install the server habitat reader");
            }
            checkGeo(observed!=null && observed.length==2 && survey.selected[1][10].equals(observed[0])
                && survey.selected[2][11].equals(observed[1]),
                "A surface or live collidable plant differs from the installed assignment");
            return observed;
        }

        public HabitatSite current() throws InterruptedException
        {
            enrolled(rule,station,player);
            at=survey.anchor(station);
            at.y=requireBed(at).height;
            checkGeo(centimetres(at.y)==cm(survey.selected[0][7]),"Ground elevation changed since the moisture survey");
            if (deposit!=null)
            {
                // End-of-read barrier. Recheck all files even if a product owner
                // reloaded its table between two native service calls.
                Survey now=new Survey(rule,station);
                checkGeo(Arrays.deepEquals(survey.selected,now.selected) && Arrays.equals(terrain,terrainAtMarker())
                    && animal.equals(wildlife(survey,at)),"The environment changed during the survey");
                Deposit again=new Deposit(now.selected[4],at);
                checkGeo(deposit.type.equals(again.type) && deposit.concentration==again.concentration,
                    "The resource pool changed during the survey");
            }
            return survey.sample(survey.selected[0]);
        }

        public HabitatReading read(HabitatConsumer role) throws InterruptedException
        {
            int index;
            switch (role)
            {
                case MATERIAL:
                    terrain=terrainAtMarker();
                    index=1;
                    break;
                case VEGETATION:
                    checkGeo(Arrays.equals(terrain,terrainAtMarker()),"Vegetation changed during the survey");
                    index=2;
                    break;
                case SPAWNS:
                    animal=wildlife(survey,at);
                    index=3;
                    break;
                case RESOURCES:
                    deposit=new Deposit(survey.selected[4],at);
                    index=4;
                    break;
                default:
                    throw new IllegalArgumentException("Unrecognized habitat consumer");
            }
            // The signed manifest binds the exact deployed table digest to the
            // release seal. The habitat and weights come from that table.
            String[] row=survey.selected[index];
            return new HabitatReading(role,survey.sample(row),survey.p.seal,cm(row[7]),
                row[8],survey.names,weights(survey.names,row[9]));
        }
    }

    /** A menu offer only checks the committed inventories. Live readings
     * are collected on selection and must never be cached as permissions. */
    public static boolean surveyInstalled(String id, obj_id station, obj_id player) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M480");
        enrolled(rule,station,player);
        new Survey(rule,station).anchor(station);
        return true;
    }

    public static final class Reading
    {
        public final Habitat habitat;
        public final String wildlife, resourceClass;
        public final int concentrationBp;
        public final long revision;

        private Reading(Habitat result, Sensors observations)
        {
            habitat=result;
            wildlife=observations.survey.selected[3][13];
            resourceClass=observations.survey.selected[4][10];
            concentrationBp=Math.round(observations.deposit.concentration*SCALE);
            revision=observations.survey.revision;
        }
    }

    /** One observed point. Does not mutate, deploy or certify the rest of the region. */
    public static Reading inspectHabitat(String id, obj_id station, obj_id player) throws InterruptedException
    {
        Entry rule = outpost_extension.require(id, "M480");
        enrolled(rule,station,player);
        Sensors live=new Sensors(rule,station,player);
        Habitat observed=outpost_geography_ecology.checkedHabitat(rule,live);
        return new Reading(observed,live);
    }
}
