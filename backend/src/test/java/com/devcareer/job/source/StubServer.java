package com.devcareer.job.source;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** 원천 API 대신 응답하는 로컬 서버. */
public class StubServer implements AutoCloseable {

	public record Reply(int status, String body) {
		public static Reply ok(String body) {
			return new Reply(200, body);
		}
	}

	private final HttpServer server;
	public final List<URI> requests = new ArrayList<>();

	public StubServer(Function<URI, Reply> handler) {
		try {
			server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		}
		catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		server.createContext("/", exchange -> {
			requests.add(exchange.getRequestURI());
			Reply reply = handler.apply(exchange.getRequestURI());
			byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
			exchange.sendResponseHeaders(reply.status(), bytes.length);
			exchange.getResponseBody().write(bytes);
			exchange.close();
		});
		server.start();
	}

	public String url() {
		return "http://127.0.0.1:" + server.getAddress().getPort();
	}

	public static String fixture(String name) {
		try (InputStream in = StubServer.class.getResourceAsStream("/fixtures/" + name)) {
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		}
		catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	@Override
	public void close() {
		server.stop(0);
	}
}
