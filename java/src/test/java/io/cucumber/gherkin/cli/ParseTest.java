package io.cucumber.gherkin.cli;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.Files.newInputStream;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

class ParseTest {

    static final Path minimalFeature = Paths.get("../testdata/src/minimal.feature");
    static final Path invalidFeature = Paths.get("../testdata/src/invalid.feature");
    static final Path unformattedFeature = Paths.get("../testdata/src/minimal-unformatted.feature");

    final ByteArrayOutputStream out = new ByteArrayOutputStream();
    final StringWriter err = new StringWriter();

    @TempDir
    Path tmp;

    CommandLine cmd;
    InputStream originalSystemIn;
    PrintStream originalSystemOut;

    @BeforeEach
    void setup() {
        cmd = GherkinCli.createCommandLine();
        // TODO: Use mocking, but has wrong type. Ask pico CLI for mock with PrintStream.
        originalSystemIn = System.in;
        originalSystemOut = System.out;
        System.setOut(new PrintStream(out));
        cmd.setErr(new PrintWriter(err));
    }

    @AfterEach
    void cleanup() {
        System.setIn(originalSystemIn);
        System.setOut(originalSystemOut);
    }

    @Test
    void help() {
        int exitCode = cmd.execute("parse", "--help");
        assertThat(exitCode).isZero();
    }

    @Nested
    class ParseSystemIn {

        @Test
        void minimal() throws Exception {
            System.setIn(newInputStream(minimalFeature));
            var exitCode = cmd.execute("parse");
            assertAll(
                    () -> assertThat(exitCode).isZero(),
                    () -> assertThat(out.toString(UTF_8))
                            .matches("^(\\{\"gherkinDocument\":.*}\n)*$")
                            .hasLineCount(1),
                    () -> assertThat(err.toString()).isEmpty());
        }

        @Test
        void invalid() throws Exception {
            System.setIn(newInputStream(invalidFeature));
            var exitCode = cmd.execute("parse");
            assertAll(
                    () -> assertThat(exitCode).isEqualTo(1),
                    () -> assertThat(out.toString(UTF_8))
                            .matches("^(\\{\"parseError\":.*}\n)*$")
                            .hasLineCount(1),
                    () -> assertThat(err.toString()).isEmpty());
        }
    }

    @Nested
    class MultipleArguments {

        @Test
        void files() throws Exception {
            var a = tmp.resolve("a.feature");
            Files.copy(unformattedFeature, a);

            var b = tmp.resolve("b.feature");
            Files.copy(unformattedFeature, b);

            var exitCode = cmd.execute("parse", a.toString(), b.toString());

            assertAll(
                    () -> assertThat(exitCode).isZero(),
                    () -> assertThat(out.toString(UTF_8))
                            .matches("^(\\{\"gherkinDocument\":.*}\n)*$")
                            .hasLineCount(2),
                    () -> assertThat(err.toString()).isEmpty());
        }

        @Test
        void directories() throws Exception {
            var a = tmp.resolve("a");
            Files.createDirectory(a);
            var b = a.resolve("b.feature");
            Files.copy(unformattedFeature, b);

            var c = tmp.resolve("c");
            Files.createDirectory(c);
            var d = a.resolve("d.feature");
            Files.copy(unformattedFeature, d);

            var exitCode = cmd.execute("parse", a.toString(), c.toString());

            assertAll(
                    () -> assertThat(exitCode).isZero(),
                    () -> assertThat(out.toString(UTF_8))
                            .matches("^(\\{\"gherkinDocument\":.*}\n)*$")
                            .hasLineCount(2),
                    () -> assertThat(err.toString()).isEmpty());
        }

    }

    @Nested
    class Directories {

        @Test
        void empty() {
            var exitCode = cmd.execute("format", tmp.toString());

            assertAll(
                    () -> assertThat(exitCode).isZero(),
                    () -> assertThat(err.toString()).isEmpty());
        }

        @Test
        void files() throws Exception {
            var a = tmp.resolve("a.feature");
            Files.copy(unformattedFeature, a);

            var b = tmp.resolve("b.feature");
            Files.copy(unformattedFeature, b);

            var exitCode = cmd.execute("parse", tmp.toString());

            assertAll(
                    () -> assertThat(exitCode).isZero(),
                    () -> assertThat(out.toString(UTF_8))
                            .matches("^(\\{\"gherkinDocument\":.*}\n)*$")
                            .hasLineCount(2),
                    () -> assertThat(err.toString()).isEmpty());
        }

        @Test
        void nestedDirectories() throws Exception {
            var a = tmp.resolve("a.feature");
            Files.copy(unformattedFeature, a);
            var b = tmp.resolve("b.feature");
            Files.copy(unformattedFeature, b);

            var c = tmp.resolve("c");
            Files.createDirectory(c);
            var d = c.resolve("d.feature");
            Files.copy(unformattedFeature, d);
            var e = c.resolve("e.feature");
            Files.copy(unformattedFeature, e);

            var f = c.resolve("f");
            Files.createDirectory(f);
            var g = f.resolve("g.feature");
            Files.copy(unformattedFeature, g);
            var h = f.resolve("h.feature");
            Files.copy(unformattedFeature, h);

            var exitCode = cmd.execute("parse", tmp.toString());

            assertAll(
                    () -> assertThat(exitCode).isZero(),
                    () -> assertThat(out.toString(UTF_8))
                            .matches("^(\\{\"gherkinDocument\":.*}\n)*$")
                            .hasLineCount(6),
                    () -> assertThat(err.toString()).isEmpty());
        }

        @Test
        void mixed() throws Exception {
            var a = tmp.resolve("a.feature");
            Files.copy(minimalFeature, a);

            var b = tmp.resolve("b.txt");
            var contents = "hello world";
            Files.writeString(b, contents);

            var exitCode = cmd.execute("parse", tmp.toString());

            assertAll(
                    () -> assertThat(exitCode).isZero(),
                    () -> assertThat(out.toString(UTF_8))
                            .matches("^(\\{\"gherkinDocument\":.*}\n)*$")
                            .hasLineCount(1),
                    () -> assertThat(err.toString()).isEmpty());
        }
    }
}
