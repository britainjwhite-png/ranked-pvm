package com.rankedpvm;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.geom.Arc2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.ui.FontManager;
import net.runelite.client.util.ImageUtil;

/** A small picture of your own rank to paste into Discord, made only when you press "Copy my rank card". */
@Slf4j
class RankCard
{
	static class Info
	{
		final String name;
		final String tier;
		final int sr;
		final Integer change;
		final String next;
		final Integer toNext;
		final String best;
		final Integer raids;

		Info(String name, String tier, int sr, Integer change, String next, Integer toNext, String best, Integer raids)
		{
			this.name = name;
			this.tier = tier;
			this.sr = sr;
			this.change = change;
			this.next = next;
			this.toNext = toNext;
			this.best = best;
			this.raids = raids;
		}
	}

	private static final List<String> TIERS = Arrays.asList("Initiate", "Scribe", "Keeper", "Warden", "Curator", "Eye of the Archive");
	private static final Color[] LIGHT = {new Color(0xdc9e6b), new Color(0xe6eaef), new Color(0xffdb73), new Color(0x8cebdb), new Color(0xcca8ff), new Color(0xffb366)};
	private static final int W = 560;
	private static final int H = 200;

	static BufferedImage draw(Info i)
	{
		int t = Math.max(0, TIERS.indexOf(i.tier));
		BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = img.createGraphics();
		g.setColor(new Color(0x15181e));
		g.fillRect(0, 0, W, H);
		g.setColor(LIGHT[t]);
		g.fillRect(0, 0, W, 5);
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g.setStroke(new BasicStroke(7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.setColor(new Color(0x2a2e38));
		g.drawOval(30, 34, 132, 132);
		g.setColor(LIGHT[t]);
		g.draw(new Arc2D.Float(30, 34, 132, 132, 90, -360, Arc2D.OPEN));
		g.drawImage(ImageUtil.loadImageResource(RankCard.class, "tiers/" + t + "_96.png"), 48, 52, 96, 96, null);

		Font bold = FontManager.getRunescapeBoldFont();
		Font plain = FontManager.getRunescapeFont();
		text(g, bold, 32, i.name, 190, 58, Color.WHITE);
		text(g, bold, 32, i.tier, 190, 96, LIGHT[t]);
		String sr = i.sr + " SR";
		text(g, bold, 32, sr, 190, 134, Color.WHITE);
		if (i.change != null && i.change != 0)
		{
			int x = 190 + g.getFontMetrics().stringWidth(sr) + 14;
			text(g, bold, 32, (i.change > 0 ? "+" : "") + i.change, x, 134, i.change > 0 ? new Color(0x6fdc9c) : new Color(0xef7a6b));
		}
		String line = (i.raids == null ? "" : i.raids + " ranked raids") + (i.best == null ? "" : (i.raids == null ? "" : "   ") + "Best skill: " + i.best);
		text(g, plain, 16, line, 190, 160, new Color(0xc2c8d0));
		text(g, plain, 16, "The Fractured Archive   rankedpvm.com", 190, 182, new Color(0x9aa1ad));
		g.dispose();
		return img;
	}

	private static void text(Graphics2D g, Font f, int size, String s, int x, int y, Color c)
	{
		g.setFont(f.deriveFont((float) size));
		g.setColor(Color.BLACK);
		g.drawString(s, x + size / 16, y + size / 16);
		g.setColor(c);
		g.drawString(s, x, y);
	}

	static boolean copy(Info info)
	{
		try
		{
			BufferedImage img = draw(info);
			Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new Transferable()
			{
				@Override
				public DataFlavor[] getTransferDataFlavors()
				{
					return new DataFlavor[]{DataFlavor.imageFlavor};
				}

				@Override
				public boolean isDataFlavorSupported(DataFlavor flavor)
				{
					return DataFlavor.imageFlavor.equals(flavor);
				}

				@Override
				public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException
				{
					if (!isDataFlavorSupported(flavor))
					{
						throw new UnsupportedFlavorException(flavor);
					}
					return img;
				}
			}, null);
			return true;
		}
		catch (Exception e)
		{
			log.debug("Ranked PvM could not copy the rank card", e);
			return false;
		}
	}
}
