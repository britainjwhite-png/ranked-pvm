package com.rankedpvm;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import net.runelite.client.party.messages.PartyMemberMessage;

/**
 * Sent over RuneLite Party only by a player who turned on "Share my rank with my party". It holds only that player's own
 * rank, signed by the Ranked PvM server, so teammates' plugins can check it is real.
 */
@Getter
@NoArgsConstructor
@AllArgsConstructor
class RankShareMessage extends PartyMemberMessage
{
	private String payload;
	private String sig;
}
