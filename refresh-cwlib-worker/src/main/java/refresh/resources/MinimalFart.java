package refresh.resources;

import java.util.ArrayList;
import java.util.Iterator;

import cwlib.types.archives.Fart;
import cwlib.types.archives.Fat;
import cwlib.types.data.SHA1;

public class MinimalFart {
    public ArrayList<MinimalFat> fats = new ArrayList<>();
    public SHA1 headerHash;

    public MinimalFart(Fart old, SHA1 headerHash) {
        Iterator<Fat> fatIterator = old.iterator();

        while (fatIterator.hasNext()) {
            this.fats.add(new MinimalFat(fatIterator.next()));
        }

        if (headerHash != null) {
            this.headerHash = headerHash;
        }
    }
}
