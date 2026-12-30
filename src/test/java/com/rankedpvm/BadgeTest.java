package com.rankedpvm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyFactory;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import org.junit.Before;
import org.junit.Test;

/**
 * Party ranks: a teammate's rank is shown only when the server signed it. These tests make a key pair like the
 * server's (ECDSA P-256) and check that forged, changed or old badges are refused.
 */
public class BadgeTest
{
	private static final long NOW = 1_800_000_000L;
	private final Gson gson = new Gson();
	private KeyPair server;

	@Before
	public void makeKey() throws Exception
	{
		KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
		g.initialize(new ECGenParameterSpec("secp256r1"));
		server = g.generateKeyPair();
	}

	private static String payload(long issuedAt)
	{
		String json = "{\"rsn\":\"Downfall Os\",\"tier\":\"Curator\",\"sr\":1735,\"iat\":" + issuedAt + "}";
		return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
	}

	private static String sign(KeyPair key, String payloadB64) throws Exception
	{
		Signature s = Signature.getInstance("SHA256withECDSA");
		s.initSign(key.getPrivate());
		s.update(Base64.getDecoder().decode(payloadB64));
		return Base64.getEncoder().encodeToString(s.sign());
	}

	@Test
	public void acceptsABadgeTheServerSigned() throws Exception
	{
		String p = payload(NOW - 60);
		JsonObject o = RankedPvmPlugin.verifiedBadge(server.getPublic(), p, sign(server, p), gson, NOW);
		assertNotNull(o);
		assertEquals("Curator", o.get("tier").getAsString());
		assertEquals(1735, o.get("sr").getAsInt());
	}

	@Test
	public void refusesABadgeSignedByAnyoneElse() throws Exception
	{
		KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
		g.initialize(new ECGenParameterSpec("secp256r1"));
		KeyPair forger = g.generateKeyPair();
		String p = payload(NOW - 60);
		assertNull(RankedPvmPlugin.verifiedBadge(server.getPublic(), p, sign(forger, p), gson, NOW));
	}

	@Test
	public void refusesABadgeThatWasChanged() throws Exception
	{
		String p = payload(NOW - 60);
		String sig = sign(server, p);
		String changed = Base64.getEncoder().encodeToString(
			new String(Base64.getDecoder().decode(p), StandardCharsets.UTF_8).replace("1735", "1999").getBytes(StandardCharsets.UTF_8));
		assertNull(RankedPvmPlugin.verifiedBadge(server.getPublic(), changed, sig, gson, NOW));
	}

	@Test
	public void refusesABadgeOlderThan48Hours() throws Exception
	{
		String old = payload(NOW - 48 * 3600 - 1);
		assertNull(RankedPvmPlugin.verifiedBadge(server.getPublic(), old, sign(server, old), gson, NOW));
		String justInTime = payload(NOW - 48 * 3600);
		assertNotNull(RankedPvmPlugin.verifiedBadge(server.getPublic(), justInTime, sign(server, justInTime), gson, NOW));
	}

	@Test
	public void shippedServerKeyIsAValidEcKey() throws Exception
	{
		// party badges are checked with this key, shipped in the plugin, so no server call is needed
		PublicKey k = KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(RankedPvmPlugin.BADGE_KEY)));
		assertEquals("EC", k.getAlgorithm());
	}
}
