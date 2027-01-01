package com.yushifishish.waterfall.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import com.yushifishish.waterfall.client.ui.WaterfallScreen;

public class ModMenuIntegration implements ModMenuApi {
	@Override
	public ConfigScreenFactory<?> getModConfigScreenFactory() {
		return parent -> new WaterfallScreen(parent, WaterfallScreen.TAB_SETTINGS);
	}
}

