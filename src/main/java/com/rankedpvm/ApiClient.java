package com.rankedpvm;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Talks to api.rankedpvm.com. Every call is queued on OkHttp's own threads (never the client thread) and reports back
 * through the callback with the parsed JSON, or null on any failure.
 */
@Slf4j
class ApiClient
{
	static final String BASE = "https://api.rankedpvm.com";
	private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

	private final OkHttpClient http;
	private final Gson gson;

	ApiClient(OkHttpClient http, Gson gson)
	{
		this.http = http;
		this.gson = gson;
	}

	void newInstall(Consumer<JsonObject> done)
	{
		send(new Request.Builder().url(BASE + "/v1/install").post(RequestBody.create(JSON, "{}")).build(), done);
	}

	void newLinkCode(String secret, Consumer<JsonObject> done)
	{
		send(auth(secret).url(BASE + "/v1/link-code").post(RequestBody.create(JSON, "{}")).build(), done);
	}

	void me(String secret, Consumer<JsonObject> done)
	{
		send(auth(secret).url(BASE + "/v1/me").get().build(), done);
	}

	void publicKey(Consumer<JsonObject> done)
	{
		send(new Request.Builder().url(BASE + "/v1/pubkey").get().build(), done);
	}

	void uploadRoom(String secret, String roomJson, Consumer<JsonObject> done)
	{
		send(auth(secret).url(BASE + "/v1/rooms").post(RequestBody.create(JSON, roomJson)).build(), done);
	}

	private static Request.Builder auth(String secret)
	{
		return new Request.Builder().header("Authorization", "Bearer " + secret);
	}

	private void send(Request request, Consumer<JsonObject> done)
	{
		http.newCall(request).enqueue(new Callback()
		{
			@Override
			public void onFailure(Call call, IOException e)
			{
				log.debug("Ranked PvM request failed: {}", request.url().encodedPath(), e);
				done.accept(null);
			}

			@Override
			public void onResponse(Call call, Response response)
			{
				try (ResponseBody body = response.body())
				{
					if (!response.isSuccessful() || body == null)
					{
						log.debug("Ranked PvM request {} returned {}", request.url().encodedPath(), response.code());
						done.accept(null);
						return;
					}
					done.accept(gson.fromJson(body.string(), JsonObject.class));
				}
				catch (Exception e)
				{
					log.debug("Ranked PvM response could not be read", e);
					done.accept(null);
				}
			}
		});
	}
}
