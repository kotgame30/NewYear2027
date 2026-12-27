package frostbases.mixin;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Do not resolve a single Create class in profiles without the mod. */
public final class OptionalTargets implements IMixinConfigPlugin {
    @Override public List<String> getMixins() {
        return LoadingModList.get().getModFileById("create") == null ? List.of() :
            List.of("CreateChecksMixin", "CreateBreakMixin", "CreateDisassemblyMixin",
                "CreateDriveMixin", "CreateSocketMixin");
    }
    @Override public void onLoad(String pkg) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String target, String mixin) { return true; }
    @Override public void acceptTargets(Set<String> mine, Set<String> other) {}
    @Override public void preApply(String target, ClassNode node, String name, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String name, IMixinInfo info) {}
}
