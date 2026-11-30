package io.cucumber.gherkin.cli;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

class GherkinCliTest {

    final StringWriter out = new StringWriter();
    final StringWriter err = new StringWriter();
    final CommandLine cmd = GherkinCli.createCommandLine();


    @BeforeEach
    void setup() {
        cmd.setErr(new PrintWriter(err));
        cmd.setOut(new PrintWriter(out));
    }

    @Test
    void help() {
        int exitCode = cmd.execute("--help");
        assertThat(exitCode).isZero();
    }

    @Test
    void version() {
        var exitCode = cmd.execute("--version");
        assertAll(
                () -> assertThat(exitCode).isZero(),
                () -> assertThat(out.toString())
                        .hasLineCount(6)
                        .matches(Pattern.compile("""
                                        gherkin \\d+\\.\\d+\\.\\d+(-SNAPSHOT)?
                                        gherkin-cli \\d+\\.\\d+\\.\\d+(-SNAPSHOT)?
                                        gherkin-formatter \\d+\\.\\d+\\.\\d+(-SNAPSHOT)?
                                        jackson \\d+\\.\\d+\\.\\d+(-SNAPSHOT)?
                                        messages \\d+\\.\\d+\\.\\d+(-SNAPSHOT)?
                                        messages-ndjson \\d+\\.\\d+\\.\\d+(-SNAPSHOT)?
                                        """,
                                Pattern.MULTILINE
                        ))
        );
    }

}
