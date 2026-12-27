package fw.trials;

import net.neoforged.fml.common.Mod;

/** Campaign compatibility and shared expedition lifecycle. */
@Mod("frosttrials")
public final class Trials {
    public Trials(net.neoforged.bus.api.IEventBus mod){
        Relics.register(mod);
        Returns.register();
        Journal.register(mod);
    }
}
