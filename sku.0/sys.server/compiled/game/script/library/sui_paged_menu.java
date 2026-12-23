package script.library;

import java.util.Arrays;

// Definitions are shared. A Page is reconstructed for each request from the player's cursor.
public final class sui_paged_menu
{
    public static final int PAGE_SIZE = 10;

    public sui_paged_menu()
    {
        // Required by SWG's script loader.
    }

    // SWG instantiates each class (including nested classes) in a separate loader.
    // All need public no-arg constructors and public cross-class access.
    public static final class Item
    {
        public final String label;
        private final String action;
        private final Item[] children;

        public Item()
        {
            this("");
        }

        public int size()
        {
            return children == null ? -1 : children.length;
        }

        public Item child(int index)
        {
            return children[index];
        }

        public String action()
        {
            return action;
        }

        public Item(String label, String action)
        {
            this.label = label;
            this.action = action;
            children = null;
        }

        public Item(String label, Item... children)
        {
            this.label = label;
            this.children = children.clone();
            action = null;
        }
    }

    // One absolute item index per depth. The parent index identifies the open submenu.
    public static Page restore(Item menu, int[] cursor)
    {
        if (cursor == null || cursor.length == 0)
            return null;
        for (int i = 0; i < cursor.length; ++i)
        {
            if (menu.size() < 0 || cursor[i] < 0 || cursor[i] >= Math.max(1, menu.size()))
                return null;
            if (i == cursor.length - 1)
                return new Page(menu, cursor.clone());
            if (menu.size() == 0)
                return null;
            menu = menu.child(cursor[i]);
        }
        return null;
    }

    public static final class Page
    {
        private final Item menu;
        private final int start;
        private final int count;
        private int[] cursor;
        public final String[] rows;
        public final String title;

        public Page()
        {
            this(new Item(), new int[] { 0 });
        }

        public Page(Item menu, int[] cursor)
        {
            this.menu = menu;
            this.cursor = cursor;
            int size = menu.size();
            int number = cursor[cursor.length - 1] / PAGE_SIZE;
            start = number * PAGE_SIZE;
            count = Math.min(PAGE_SIZE, size - start);
            int pages = Math.max(1, (size + PAGE_SIZE - 1) / PAGE_SIZE);
            title = menu.label + "  (" + (number + 1) + "/" + pages + ")";
            if (size == 0)
            {
                // SUI rejects a zero-length data source.
                rows = new String[] { "(No entries)" };
                return;
            }
            rows = new String[count + (start > 0 ? 1 : 0) + (start + count < size ? 1 : 0)];
            for (int i = 0; i < count; ++i)
                rows[i] = menu.child(start + i).label;
            if (start > 0)
                rows[count] = "<< Previous Page";
            if (start + count < size)
                rows[rows.length - 1] = "Next Page >>";
        }

        public int selectedRow()
        {
            return cursor[cursor.length - 1] - start;
        }

        public int[] back()
        {
            return Arrays.copyOf(cursor, cursor.length - 1);
        }

        // Return an action only for a leaf. Navigation never dispatches a grant.
        public String select(int row)
        {
            if (row < 0 || row >= rows.length || count == 0)
                return null;
            int last = cursor.length - 1;
            if (row >= count)
            {
                cursor[last] = start > 0 && row == count ? start - PAGE_SIZE : start + PAGE_SIZE;
                return null;
            }
            cursor[last] = start + row;
            Item selected = menu.child(start + row);
            if (selected.action() == null)
                cursor = Arrays.copyOf(cursor, cursor.length + 1);
            return selected.action();
        }

        public int[] nextCursor()
        {
            return cursor.clone();
        }
    }
}
