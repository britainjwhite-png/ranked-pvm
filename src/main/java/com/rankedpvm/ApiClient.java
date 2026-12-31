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
 * through the callback with the parsed JSON, or null when the server can't be reached or is busy (worth trying again).
 * When the server refuses the request for good, the callback gets {"refused": <HTTP status>} so it isn't sent again.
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

	/** Says which character this is, so raids already on runelogs can be rated before the next one. */
	void hello(String secret, String rsn, Consumer<JsonObject> done)
	{
		JsonObject o = new JsonObject();
		o.addProperty("rsn", rsn);
		send(auth(secret).url(BASE + "/v1/hello").post(RequestBody.create(JSON, gson.toJson(o))).build(), done);
	}

	/** Puts your own name on, or takes it off, the public top ranks page. Off until you switch it on. */
	void topRanks(String secret, boolean show, Consumer<JsonObject> done)
	{
		JsonObject o = new JsonObject();
		o.addProperty("show", show);
		send(auth(secret).url(BASE + "/v1/leaderboard").post(RequestBody.create(JSON, gson.toJson(o))).build(), done);
	}

	/** Deletes everything this install has sent. */
	void deleteMe(String secret, Consumer<JsonObject> done)
	{
		send(auth(secret).url(BASE + "/v1/me").delete().build(), done);
	}

	void uploadRoom(String secret, String roomJson, Consumer<JsonObject> done)
	{
		send(auth(secret).url(BASE + "/v1/rooms").post(RequestBody.create(JSON, roomJson)).build(), done);
	}

	private static Request.Builder auth(String secret)
	{
		return new Request.Builder().header("Authorization", "Bearer " + secret);
	}

	/** 400, 401 and 409 will never succeed on a retry; anything else (busy, full, down) is worth trying again: null. */
	static JsonObject refusal(int code)
	{
		if (code != 400 && code != 401 && code != 409)
		{
			return null;
		}
		JsonObject o = new JsonObject();
		o.addProperty("refused", code);
		return o;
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
						done.accept(refusal(response.code()));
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
