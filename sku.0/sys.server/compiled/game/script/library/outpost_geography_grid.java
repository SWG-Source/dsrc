package script.library;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** One bounded patch, vertex rows from south to north. Cells own their west and south edges. */
abstract class outpost_geography_grid extends outpost_geography_data
{
    static final int[] DC = {1, 0, -1, 0}, DR = {0, 1, 0, -1};

    static final class Grid
    {
        final int west, south, pitch, width, height, east, north;
        final int[] bed;
        final String[] tile;
        final int samples, cells;

        Grid(Policy p)
        {
            String[] row = p.read("grid", 5);
            west = cm(row[0]);
            south = cm(row[1]);
            pitch = (int)whole(row[2], 1, 1000000);
            width = (int)whole(row[3], 1, 64);
            height = (int)whole(row[4], 1, 64);
            east = west + width * pitch;
            north = south + height * pitch;
            checkGeo(east <= LIMIT && north <= LIMIT, "Patch exceeds scene range");
            samples = (width+1)*(height+1);
            cells = width * height;
            bed = new int[samples];
            Arrays.fill(bed, Integer.MIN_VALUE);
            tile = new String[cells];
            Set<String> remaining = new HashSet<>();
            for (String source : p.base.list("geometry"))
                remaining.add(source.substring(0, source.indexOf(':')));
            int count = p.count("tiles", 1, 256);
            checkGeo(count == remaining.size(), "Include all terrain tiles in this release");
            for (int t = 0; t < count; t++)
            {
                String[] r = p.read("tile", 5);
                String owner = label(r[0]);
                checkGeo(remaining.remove(owner), "Unknown or duplicate terrain tile");
                int x = (int)whole(r[1], 0, width-1), z = (int)whole(r[2], 0, height-1);
                int nx = (int)whole(r[3], 1, width-x), nz = (int)whole(r[4], 1, height-z);
                for (int j = 0; j <= nz; j++)
                {
                    String[] line = p.read("heights", nx+1);
                    for (int i = 0; i <= nx; i++)
                    {
                        int k = vertex(x+i, z+j);
                        int y = cm(line[i]);
                        checkGeo(bed[k] == Integer.MIN_VALUE || bed[k] == y, "Terrain edge height mismatch");
                        bed[k] = y;
                        if (i < nx && j < nz)
                        {
                            int cell = index(x+i,z+j);
                            checkGeo(tile[cell] == null, "Terrain tiles overlap");
                            tile[cell] = owner;
                        }
                    }
                }
            }
            for (String owner : tile)
                checkGeo(owner != null, "Uncovered cells would split the terrain mesh");
        }

        int index(int x, int z)
        {
            checkGeo(x >= 0 && x < width && z >= 0 && z < height, "Unknown terrain cell");
            return x + z * width;
        }

        int cell(String x, String z)
        {
            return index((int)whole(x,0,width-1), (int)whole(z,0,height-1));
        }

        int markerCell(script.location site)
        {
            int x=centimetres(site.x), z=centimetres(site.z);
            checkGeo(inside(x,z,0),"The marker is outside this terrain patch");
            return index((x-west)/pitch,(z-south)/pitch);
        }

        int vertex(int x, int z) { return x + z*(width+1); }
        int x(int col) { return west + pitch*col; }
        int z(int row) { return south + pitch*row; }

        boolean inside(double x, double z, double margin)
        {
            return x - margin >= west && z - margin >= south && x + margin < east && z + margin < north;
        }

        // SW to NE diagonal. A shared vertex has the same index in both tiles.
        int[] triangles()
        {
            int[] faces = new int[cells * 6];
            int k = 0;
            for (int z = 0; z < height; z++)
                for (int x = 0; x < width; x++)
                {
                    int a = vertex(x,z), b = a+1, c = a+width+1, d = c+1;
                    faces[k++] = a; faces[k++] = c; faces[k++] = d;
                    faces[k++] = a; faces[k++] = d; faces[k++] = b;
                }
            return faces;
        }

        // The squared gradient on either triangular face must fit the class
        // limit. Never use an average rise that could hide a steep shoulder.
        boolean grade(int[] vertices, int cell, int perMille)
        {
            int a = vertex(cell%width,cell/width), b = a+1, c = a+width+1, d = c+1;
            // Compare integer squared rises. Splitting at 1000 avoids long
            // overflow and leaves no host-dependent rounding on the limit.
            long rise=(long)pitch*perMille, whole=rise/1000, rest=rise%1000;
            long maximum=whole*whole+(2000*whole*rest+rest*rest)/1000000;
            long dx=vertices[d]-vertices[c], dz=vertices[c]-vertices[a];
            long ux=vertices[b]-vertices[a], uz=vertices[d]-vertices[b];
            return dx*dx+dz*dz<=maximum && ux*ux+uz*uz<=maximum;
        }

        byte[] navigation(int[] vertices, int perMille)
        {
            byte[] links = new byte[cells];
            for (int i = 0; i < cells; i++)
                if (grade(vertices,i,perMille)) links[i] = 16;
            for (int i = 0; i < cells; i++)
            {
                if (links[i] == 0) continue;
                int x = i % width, z = i / width;
                for (int d = 0; d < 4; d++)
                {
                    int col = x+DC[d], row = z+DR[d];
                    if (col >= 0 && col < width && row >= 0 && row < height && links[index(col,row)] != 0)
                        links[i] |= (byte)(1 << d);
                }
            }
            return links;
        }

        boolean[] connected(byte[] nav, int start, boolean[] blocked)
        {
            boolean[] reached = new boolean[cells];
            checkGeo(nav[start] != 0 && (blocked == null || !blocked[start]), "No walkable connection at the starting cell");
            ArrayDeque<Integer> queue = new ArrayDeque<>();
            reached[start] = true;
            queue.add(start);
            while (!queue.isEmpty())
            {
                int i = queue.remove();
                for (int d = 0; d < 4; d++)
                    if ((nav[i] & (1 << d)) != 0)
                    {
                        int j = i + DC[d] + DR[d]*width;
                        if (!reached[j] && (blocked == null || !blocked[j]))
                        {
                            reached[j] = true;
                            queue.add(j);
                        }
                    }
            }
            return reached;
        }
    }

    // A compiled patch has explicit passage and obstruction assertions. Each
    // asserted route must be walkable on the generated graph, including seams.
    static byte[] passageChecks(Policy p, Grid grid, java.util.List<int[]> retained)
    {
        return checkPassages(p,grid,p.count("grade",0,100000),retained);
    }

    static byte[] checkPassages(Policy p, Grid grid, int slope, java.util.List<int[]> retained)
    {
        byte[] nav = grid.navigation(grid.bed, slope);
        int routes = p.count("passages",1,64);
        for (int i = 0; i < routes; ++i)
        {
            String[] r = p.read("pass",4);
            int start = grid.cell(r[0],r[1]), end = grid.cell(r[2],r[3]);
            checkGeo(start != end && grid.connected(nav,start,null)[end], "Published route is not connected");
            if (retained!=null) retained.add(new int[]{start,end});
        }
        int walls = p.count("walls",0,grid.cells);
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < walls; ++i)
        {
            String[] wall = p.read("wall",2);
            int cell = grid.cell(wall[0],wall[1]);
            checkGeo(nav[cell] == 0 && seen.add(cell), "A reserved face became passable or was repeated");
        }
        return nav;
    }
}
