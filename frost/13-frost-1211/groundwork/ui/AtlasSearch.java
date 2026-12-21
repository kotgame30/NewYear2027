package groundwork;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Search only text already visible on a marker, never linked notes or hidden routes. */
final class AtlasSearch {
    static final int MAX_QUERY=64;
    private static final Pattern SEP=Pattern.compile("[^\\p{L}\\p{N}]+");

    static boolean matches(String query,String visibleLabel,String visibleKind){
        if(query==null || query.length()>MAX_QUERY)return false;
        String words=plain(query);
        if(words.isEmpty())return true;
        String searchable=plain(visibleLabel+" "+visibleKind);
        for(String word:words.split(" "))if(!searchable.contains(word))return false;
        return true;
    }

    private static String plain(String s){
        String folded=Normalizer.normalize(s,Normalizer.Form.NFKC).toLowerCase(Locale.ROOT).replace('ё','е');
        return SEP.matcher(folded).replaceAll(" ").strip();
    }

    private AtlasSearch(){}
}
