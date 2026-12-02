package io.cucumber.gherkin.cli;

import io.cucumber.messages.ndjson.Json;
import io.cucumber.messages.ndjson.Serializer;
import io.cucumber.messages.types.Envelope;

final class JsonUtil {

    private static final Json instance = Json.instance().orElseThrow();

    private JsonUtil(){
        /* no-op */
    }

    static Serializer<Envelope> serializer() {
        return instance.serializer(Envelope.class);
    }

}
