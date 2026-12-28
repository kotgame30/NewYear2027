package frostbases;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Local preference. Never read or written by a station or a dedicated server. */
public final class LocalSound {
    private static final ModConfigSpec.Builder BUILDER=new ModConfigSpec.Builder();
    private static final ModConfigSpec.BooleanValue REACTIONS=BUILDER
        .comment("Play nearby workshop character reactions and local voice clips. Functional alarms always remain enabled.")
        .define("workshopReactions",true);
    static final ModConfigSpec SPEC=BUILDER.build();
    private LocalSound(){}
    public static boolean enabled(){return SPEC.isLoaded() && REACTIONS.get();}
    public static void toggle(){if(SPEC.isLoaded()){REACTIONS.set(!REACTIONS.get());REACTIONS.save();}}
}
