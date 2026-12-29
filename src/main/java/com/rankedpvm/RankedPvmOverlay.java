package com.rankedpvm;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

/** Optional small box with your own tier and SR. Off by default; hidden in the raid unless the player chooses otherwise. */
class RankedPvmOverlay extends OverlayPanel
{
	private static final Color GOLD = new Color(232, 180, 60);
	private final RankedPvmPlugin plugin;
	private final RankedPvmConfig config;

	@Inject
	RankedPvmOverlay(RankedPvmPlugin plugin, RankedPvmConfig config)
	{
		super(plugin);
		this.plugin = plugin;
		this.config = config;
		setPosition(OverlayPosition.TOP_LEFT);
	}

	@Override
	public Dimension render(Graphics2D graphics)
	{
		if (!config.showOverlay() || plugin.getOverlayTier() == null || (!config.overlayInRaids() && plugin.isInRaid()))
		{
			return null;
		}
		panelComponent.getChildren().add(TitleComponent.builder().text(plugin.getOverlayTier()).color(GOLD).build());
		panelComponent.getChildren().add(LineComponent.builder().left("SR").right(plugin.getOverlaySr()).build());
		if (plugin.getOverlayNext() != null)
		{
			panelComponent.getChildren().add(LineComponent.builder().left("Next").right(plugin.getOverlayNext()).build());
		}
		return super.render(graphics);
	}
}
