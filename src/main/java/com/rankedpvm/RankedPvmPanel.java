package com.rankedpvm;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.ImageIcon;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.ImageUtil;

/**
 * Side panel: your rank, your last room, and the code for /link. Shown only between fights; it never gives
 * in-fight advice. All updates go through SwingUtilities.invokeLater.
 */
class RankedPvmPanel extends PluginPanel
{
	private final JLabel status = label("", FontManager.getRunescapeSmallFont(), Color.LIGHT_GRAY);
	private final JLabel rank = label("", FontManager.getRunescapeBoldFont(), new Color(232, 180, 60));
	private final JLabel rankDetail = label("", FontManager.getRunescapeSmallFont(), Color.WHITE);
	/** headings (and the gap under them) that only show while there is something below them */
	private final JLabel rankHead = section("Your TFA rank");
	private final JLabel linkHead = section("Discord");
	private final java.awt.Component rankGap = Box.createVerticalStrut(12);
	private final java.awt.Component linkGap = Box.createVerticalStrut(12);
	private final JLabel link = label("", FontManager.getRunescapeSmallFont(), Color.WHITE);
	private final JLabel lastRoom = label("No room recorded yet this session.", FontManager.getRunescapeSmallFont(), Color.LIGHT_GRAY);
	private final JLabel party = label("", FontManager.getRunescapeSmallFont(), Color.WHITE);
	final JButton newCode = new JButton("New link code");
	final JButton openCard = new JButton("Open my report card");
	final JButton deleteData = new JButton("Delete my data");
	final JButton howRanks = new JButton("How ranks work");
	private final JPanel ladderBox = new JPanel();
	private static final String[] TIERS = {"Initiate", "Scribe", "Keeper", "Warden", "Curator", "Eye of the Archive"};
	private java.util.List<Object[]> ladder = java.util.Arrays.asList(
		new Object[]{"Initiate", 0}, new Object[]{"Scribe", 1267}, new Object[]{"Keeper", 1417},
		new Object[]{"Warden", 1567}, new Object[]{"Curator", 1717}, new Object[]{"Eye of the Archive", 1830});
	private String currentTier;
	final JButton refresh = new JButton("Refresh");

	RankedPvmPanel()
	{
		super(false);
		rankDetail.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
		link.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARK_GRAY_COLOR);
		JPanel body = new JPanel();
		body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
		body.setBackground(ColorScheme.DARK_GRAY_COLOR);
		body.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

		body.add(label("Ranked PvM", FontManager.getRunescapeBoldFont(), Color.WHITE));
		body.add(Box.createVerticalStrut(4));
		body.add(status);
		body.add(Box.createVerticalStrut(12));
		body.add(rankHead);
		body.add(rank);
		body.add(rankDetail);
		openCard.setAlignmentX(LEFT_ALIGNMENT);
		openCard.setVisible(false);
		body.add(openCard);
		body.add(rankGap);
		body.add(section("Ranks"));
		ladderBox.setLayout(new BoxLayout(ladderBox, BoxLayout.Y_AXIS));
		ladderBox.setBackground(ColorScheme.DARK_GRAY_COLOR);
		ladderBox.setAlignmentX(LEFT_ALIGNMENT);
		body.add(ladderBox);
		body.add(Box.createVerticalStrut(6));
		howRanks.setAlignmentX(LEFT_ALIGNMENT);
		body.add(howRanks);
		body.add(Box.createVerticalStrut(12));
		body.add(section("Party"));
		body.add(party);
		body.add(Box.createVerticalStrut(12));
		body.add(section("Last room"));
		body.add(lastRoom);
		body.add(Box.createVerticalStrut(12));
		body.add(linkHead);
		body.add(link);
		newCode.setAlignmentX(LEFT_ALIGNMENT);
		body.add(newCode);
		body.add(linkGap);
		refresh.setAlignmentX(LEFT_ALIGNMENT);
		body.add(refresh);
		body.add(Box.createVerticalStrut(6));
		deleteData.setAlignmentX(LEFT_ALIGNMENT);
		deleteData.setToolTipText("Delete everything this PC has sent to the Ranked PvM server");
		deleteData.setVisible(false);
		body.add(deleteData);
		add(body, BorderLayout.NORTH);
		drawLadder();
		showUploadsOff();
	}

	private static JLabel label(String text, Font font, Color color)
	{
		JLabel l = new JLabel(text);
		l.setFont(font);
		l.setForeground(color);
		l.setAlignmentX(LEFT_ALIGNMENT);
		return l;
	}

	private static JLabel section(String text)
	{
		JLabel l = label(text.toUpperCase(), FontManager.getRunescapeSmallFont(), ColorScheme.LIGHT_GRAY_COLOR.darker());
		l.setBorder(BorderFactory.createEmptyBorder(0, 0, 2, 0));
		return l;
	}

	/** An empty section takes no room at all, heading included. */
	private void showSections()
	{
		boolean r = !rank.getText().isEmpty();
		rankHead.setVisible(r);
		rank.setVisible(r);
		rankDetail.setVisible(r);
		rankGap.setVisible(r);
		boolean d = !link.getText().isEmpty();
		linkHead.setVisible(d);
		link.setVisible(d);
		linkGap.setVisible(d);
	}

	private static String wrap(String text)
	{
		return "<html><body style='width:170px'>" + text + "</body></html>";
	}

	void showUploadsOff()
	{
		later(() ->
		{
			status.setText(wrap("Recording your rooms on this PC. Turn on <b>Upload rooms for TFA ranks</b> in the plugin settings to see your rank here."));
			rank.setText("");
			rank.setIcon(null);
			rankDetail.setText("");
			link.setText("");
			newCode.setVisible(false);
			openCard.setVisible(false);
			deleteData.setVisible(false);
			currentTier = null;
			drawLadder();
		});
	}

	void showStatus(String text)
	{
		later(() -> status.setText(wrap(text)));
	}

	/** The delete button shows once this PC has sent something and uploads are on. */
	void showDelete(boolean available)
	{
		later(() -> deleteData.setVisible(available));
	}

	void showLinkCode(String code)
	{
		later(() ->
		{
			link.setText(wrap("Taxpayers members: type <b>/link " + code + "</b> in the clan Discord to see your rank and report cards here. The code lasts 15 minutes."));
			newCode.setVisible(true);
		});
	}

	void showLinked()
	{
		later(() ->
		{
			link.setText(wrap("Linked to your Discord account."));
			newCode.setVisible(false);
		});
	}

	void showRank(String tier, Integer sr, Integer change, String status, String best, String workOn, Integer raids,
		String nextTier, Integer srToNext)
	{
		later(() ->
		{
			if (sr == null)
			{
				rank.setText("Not ranked yet");
				rank.setIcon(null);
				rankDetail.setText(wrap("Your rank appears after your first raids that are on runelogs (Combat Logger: you or a teammate). Ranks update hourly."));
				return;
			}
			String delta = change == null || change == 0 ? "" : (change > 0 ? " (+" + change + ")" : " (" + change + ")");
			rank.setText((tier == null ? "" : tier + " · ") + sr + " SR" + delta);
			int t = java.util.Arrays.asList("Initiate", "Scribe", "Keeper", "Warden", "Curator", "Eye of the Archive").indexOf(tier);
			rank.setIcon(t < 0 ? null : new ImageIcon(ImageUtil.loadImageResource(RankedPvmPlugin.class, "tiers/" + t + ".png")));
			rank.setIconTextGap(6);
			StringBuilder sb = new StringBuilder();
			if (change != null && change != 0)
			{
				sb.append(change > 0 ? "+" : "").append(change).append(" SR from your last raid<br>");
			}
			if (nextTier != null && srToNext != null)
			{
				sb.append("<b>").append(srToNext).append(" SR</b> to ").append(nextTier).append("<br>");
			}
			else if (sr != null && tier != null && nextTier == null && srToNext == null && "Eye of the Archive".equals(tier))
			{
				sb.append("Top tier<br>");
			}
			if ("provisional".equals(status))
			{
				sb.append("Placement raids still to go.<br>");
			}
			if (best != null)
			{
				sb.append("Best skill: ").append(best).append("<br>");
			}
			if (workOn != null)
			{
				sb.append("Work on: ").append(workOn).append("<br>");
			}
			if (raids != null)
			{
				sb.append("Ranked raids: ").append(raids);
			}
			rankDetail.setText(wrap(sb.toString()));
		});
	}

	/** The six tiers with the SR each needs; yours is gold. */
	void showLadder(java.util.List<Object[]> fromServer, String tier)
	{
		later(() ->
		{
			if (fromServer != null && fromServer.size() == TIERS.length)
			{
				ladder = fromServer;
			}
			currentTier = tier;
			drawLadder();
		});
	}

	private void drawLadder()
	{
		ladderBox.removeAll();
		for (int i = ladder.size() - 1; i >= 0; i--)
		{
			Object[] row = ladder.get(i);
			String name = (String) row[0];
			int cut = ((Number) row[1]).intValue();
			boolean mine = name.equals(currentTier);
			JLabel l = label((mine ? "<html><b>" : "<html>") + name + "  <font color='#9aa1ad'>" + (cut == 0 ? "start" : cut + " SR") + "</font>"
				+ (mine ? "  &lt; you</b>" : "") + "</html>", FontManager.getRunescapeSmallFont(), mine ? new Color(232, 180, 60) : Color.WHITE);
			int t = java.util.Arrays.asList(TIERS).indexOf(name);
			if (t >= 0)
			{
				l.setIcon(new ImageIcon(ImageUtil.resizeImage(ImageUtil.loadImageResource(RankedPvmPlugin.class, "tiers/" + t + ".png"), 16, 16)));
				l.setIconTextGap(6);
			}
			ladderBox.add(l);
		}
		ladderBox.revalidate();
		ladderBox.repaint();
	}

	void showCardLink(boolean available)
	{
		later(() -> openCard.setVisible(available));
	}

	/** lines like "Sir Loin TM: Curator 1720" for party members who shared a verified rank */
	void showParty(java.util.List<String> lines, boolean inParty)
	{
		later(() ->
		{
			if (!inParty)
			{
				party.setText(wrap("Not in a RuneLite party."));
			}
			else if (lines.isEmpty())
			{
				party.setText(wrap("No one in your party is sharing a rank yet."));
			}
			else
			{
				party.setText(wrap(String.join("<br>", lines)));
			}
		});
	}

	void showLastRoom(String text)
	{
		later(() -> lastRoom.setText(wrap(text)));
	}

	private void later(Runnable r)
	{
		SwingUtilities.invokeLater(() ->
		{
			r.run();
			showSections();
		});
	}
}
