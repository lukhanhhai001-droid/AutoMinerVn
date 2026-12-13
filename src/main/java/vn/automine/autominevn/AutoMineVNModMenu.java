package vn.automine.autominevn;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/** Optional integration: adds Auto MineVN configuration to Mod Menu. */
public final class AutoMineVNModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return AutoMineVNClient::createConfigScreen;
    }
}
