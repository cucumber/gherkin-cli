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
import static java.nio.file.Files.readString;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

class FormatTest {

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
        int exitCode = cmd.execute("format", "--help");
        assertThat(exitCode).isZero();
    }

    @Nested
    class FormatSystemIn {

        @Test
        void formatted() throws Exception {
            System.setIn(newInputStream(minimalFeature));
            var exitCode = cmd.execute("format");
            assertAll(
                    () -> assertThat(exitCode).isZero(),
                    () -> assertThat(out.toString(UTF_8))
                            .isEqualTo(readString(minimalFeature)),
                    () -> assertThat(err.toString()).isEmpty());
        }

        @Test
        void unformatted() throws Exception {
            System.setIn(newInputStream(unformattedFeature));
            var exitCode = cmd.execute("format");
            assertAll(
                    () -> assertThat(exitCode).isZero(),
                    () -> assertThat(out.toString(UTF_8))
                            .isEqualTo(readString(minimalFeature)),
                    () -> assertThat(err.toString()).isEmpty());
        }

        @Test
        void invalid() throws Exception {
            System.setIn(newInputStream(invalidFeature));
            var exitCode = cmd.execute("format");
            assertAll(
                    () -> assertThat(exitCode).isEqualTo(1),
                    () -> assertThat(out.toString(UTF_8)).isEmpty(),
                    () -> assertThat(err.toString()).startsWith("system-in: was not a valid feature file"));
        }
    }

    @Nested
    class FormatInPlace {

        @Test
        void none() {
            var feature = tmp.resolve(minimalFeature.getFileName());

            var exitCode = cmd.execute("format", feature.toString());

            assertAll(
                    () -> assertThat(exitCode).isEqualTo(1),
                    () -> assertThat(feature).doesNotExist(),
                    () -> assertThat(err.toString()).startsWith("%s: does not exist".formatted(feature)));
        }

        @Test
        void formatted() throws Exception {
            var feature = tmp.resolve(minimalFeature.getFileName());
            Files.copy(minimalFeature, feature);

            var exitCode = cmd.execute("format", feature.toString());

            assertAll(
                    () -> assertThat(exitCode).isZero(),
                    () -> assertThat(feature).hasSameBinaryContentAs(minimalFeature),
                    () -> assertThat(err.toString()).isEmpty());
        }

        @Test
        void unformatted() throws Exception {
            var feature = tmp.resolve(unformattedFeature.getFileName());
            Files.copy(unformattedFeature, feature);

            var exitCode = cmd.execute("format", feature.toString());

            assertAll(
                    () -> assertThat(exitCode).isZero(),
                    () -> assertThat(feature).hasSameBinaryContentAs(minimalFeature),
                    () -> assertThat(err.toString()).isEmpty());
        }

        @Test
        void invalid() throws Exception {
            var feature = tmp.resolve(invalidFeature.getFileName());
            Files.copy(invalidFeature, feature);

            var exitCode = cmd.execute("format", feature.toString());

            assertAll(
                    () -> assertThat(exitCode).isEqualTo(1),
                    () -> assertThat(out.toString(UTF_8)).isEmpty(),
                    () -> assertThat(feature).hasSameBinaryContentAs(invalidFeature),
                    () -> assertThat(err.toString()).startsWith("%s: was not a valid feature file".formatted(feature)));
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

            var exitCode = cmd.execute("format", a.toString(), b.toString());

            assertAll(
                    () -> assertThat(exitCode).isZero(),
                    () -> assertThat(a).hasSameBinaryContentAs(minimalFeature),
                    () -> assertThat(b).hasSameBinaryContentAs(minimalFeature),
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

            var exitCode = cmd.execute("format", a.toString(), c.toString());

            assertAll(
                    () -> assertThat(exitCode).isZero(),
                    () -> assertThat(b).hasSameBinaryContentAs(minimalFeature),
                    () -> assertThat(d).hasSameBinaryContentAs(minimalFeature),
                    () -> assertThat(err.toString()).isEmpty());
        }

    }

    @Nested
    class FormatDirectories {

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

            var exitCode = cmd.execute("format", tmp.toString());

            assertAll(
                    () -> assertThat(exitCode).isZero(),
                    () -> assertThat(a).hasSameBinaryContentAs(minimalFeature),
                    () -> assertThat(b).hasSameBinaryContentAs(minimalFeature),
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

            var exitCode = cmd.execute("format", tmp.toString());

            assertAll(
                    () -> assertThat(exitCode).isZero(),
                    () -> assertThat(a).hasSameBinaryContentAs(minimalFeature),
                    () -> assertThat(b).hasSameBinaryContentAs(minimalFeature),
                    () -> assertThat(d).hasSameBinaryContentAs(minimalFeature),
                    () -> assertThat(e).hasSameBinaryContentAs(minimalFeature),
                    () -> assertThat(g).hasSameBinaryContentAs(minimalFeature),
                    () -> assertThat(h).hasSameBinaryContentAs(minimalFeature),
                    () -> assertThat(err.toString()).isEmpty());
        }

        @Test
        void mixed() throws Exception {
            var a = tmp.resolve("a.feature");
            Files.copy(minimalFeature, a);

            var b = tmp.resolve("b.txt");
            var contents = "hello world";
            Files.writeString(b, contents);

            var exitCode = cmd.execute("format", tmp.toString());

            assertAll(
                    () -> assertThat(exitCode).isZero(),
                    () -> assertThat(a).hasSameBinaryContentAs(minimalFeature),
                    () -> assertThat(b).content().isEqualTo(contents),
                    () -> assertThat(err.toString()).isEmpty());
        }
    }

    @Nested
    class Check {

        @Test
        void minimal() throws Exception {
            var feature = tmp.resolve(minimalFeature.getFileName());
            Files.copy(minimalFeature, feature);

            var exitCode = cmd.execute("format", "--check", feature.toString());

            assertAll(
                    () -> assertThat(exitCode).isZero(),
                    () -> assertThat(feature).hasSameBinaryContentAs(minimalFeature),
                    () -> assertThat(err.toString()).isEmpty());
        }

        @Test
        void unformatted() throws Exception {
            var feature = tmp.resolve(unformattedFeature.getFileName());
            Files.copy(unformattedFeature, feature);

            var exitCode = cmd.execute("format", "--check", feature.toString());

            assertAll(
                    () -> assertThat(exitCode).isEqualTo(1),
                    () -> assertThat(feature).hasSameBinaryContentAs(unformattedFeature),
                    () -> assertThat(err.toString()).startsWith("%s: was not properly formatted".formatted(feature)));
        }

        @Test
        void invalid() throws Exception {
            var feature = tmp.resolve(invalidFeature.getFileName());
            Files.copy(invalidFeature, feature);

            var exitCode = cmd.execute("format", "--check", feature.toString());

            assertAll(
                    () -> assertThat(exitCode).isEqualTo(1),
                    () -> assertThat(out.toString(UTF_8)).isEmpty(),
                    () -> assertThat(feature).hasSameBinaryContentAs(invalidFeature),
                    () -> assertThat(err.toString()).startsWith("%s: was not a valid feature file".formatted(feature)));
        }
    }
}
