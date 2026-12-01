module io.cucumber.messages.cli {
    requires com.fasterxml.jackson.annotation;
    requires info.picocli;
    requires io.cucumber.gherkin;
    requires io.cucumber.messages.ndjson;
    requires io.cucumber.messages;
    requires org.jspecify;
    requires tools.jackson.databind;
    requires io.cucumber.gherkin.formatter;

    opens io.cucumber.gherkin.cli to info.picocli;

}