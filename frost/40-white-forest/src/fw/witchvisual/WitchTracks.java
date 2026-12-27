package fw.witchvisual;

import java.io.*;

/** Server-safe. R3 ships small FWC1 subsets cut directly from the visual samples.
 * Legacy or unoptimised development banks still load through the original path.
 */
final class WitchTracks {
    private static final String ROOT="/assets/frostwitchvisual/animation/";
    private WitchTracks(){}
    static InputStream open(String name)throws IOException {
        InputStream subset=WitchTracks.class.getResourceAsStream(ROOT+"logic/"+name);
        if(subset!=null)return subset;
        InputStream full=WitchTracks.class.getResourceAsStream(ROOT+name);
        if(full==null)throw new FileNotFoundException(name);
        return full;
    }
}
