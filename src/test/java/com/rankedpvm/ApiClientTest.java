package com.rankedpvm;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import okhttp3.OkHttpClient;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import org.junit.Test;

public class ApiClientTest
{
	/** Turning the plugin off must end all contact with the server, whatever is still trying to call it. */
	@Test
	public void sendsNothingOnceClosed()
	{
		AtomicInteger requests = new AtomicInteger();
		OkHttpClient http = new OkHttpClient.Builder().addInterceptor(chain ->
		{
			requests.incrementAndGet();
			throw new java.io.IOException("no network in tests");
		}).build();
		ApiClient api = new ApiClient(http, new Gson());
		api.close();
		List<JsonObject> answers = new ArrayList<>();
		api.newInstall(answers::add);
		api.me("s", answers::add);
		api.hello("s", "Name", answers::add);
		api.uploadRoom("s", "{}", answers::add);
		api.newLinkCode("s", answers::add);
		api.deleteMe("s", answers::add);
		assertEquals("every caller still hears back, so rooms are kept", 6, answers.size());
		answers.forEach(a -> assertNull(a));
		assertEquals(0, http.dispatcher().runningCallsCount() + http.dispatcher().queuedCallsCount());
		assertEquals(0, requests.get());
	}
}
