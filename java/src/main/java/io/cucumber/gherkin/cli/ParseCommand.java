package io.cucumber.gherkin.cli;

import io.cucumber.gherkin.GherkinDocumentParser;
import io.cucumber.gherkin.ParserException;
import io.cucumber.gherkin.SourceParser;
import io.cucumber.gherkin.cli.ParseCommand.ParseTask.FileParseTask;
import io.cucumber.gherkin.cli.ParseCommand.ParseTask.IOParseTask;
import io.cucumber.messages.MessageToNdjsonWriter;
import io.cucumber.messages.types.Envelope;
import io.cucumber.messages.types.GherkinDocument;
import io.cucumber.messages.types.ParseError;
import org.jspecify.annotations.Nullable;
import picocli.CommandLine;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;

@CommandLine.Command(
        name = "parse",
        description = "Parse Gherkin documents.",
        mixinStandardHelpOptions = true
)
final class ParseCommand implements Callable<Integer> {

    @CommandLine.Parameters(
            arity = "0..*",
            index = "0",
            paramLabel = "files",
            description = "The input files and or directories containing Gherkin documents." +
                    "Only files in directories ending with .feature are parsed." +
                    "Explicitly provided files are always parsed."
    )
    private @Nullable List<Path> files;

    @Override
    public Integer call() throws IOException {
        try (var executor = new ParseTaskExecutor()) {
            return parseTasks().stream()
                    .mapToInt(executor::execute)
                    .max()
                    .orElse(0);
        }
    }


    private List<ParseTask> parseTasks() {
        if (files == null) {
            return List.of(new IOParseTask());
        }
        return FileUtils.findFiles(files, FileUtils::isFeatureFile)
                .map(file -> (ParseTask) new FileParseTask(file))
                .toList();
    }

    private static final class ParseTaskExecutor implements AutoCloseable {

        private final SourceParser sourceParser;
        private final GherkinDocumentParser gherkinDocumentParser;
        private final MessageToNdjsonWriter writer;

        private ParseTaskExecutor() {
            this.sourceParser = SourceParser.builder().build();
            this.gherkinDocumentParser = GherkinDocumentParser.builder().build();
            this.writer = new MessageToNdjsonWriter(
                    new NonClosingOutputStream(System.out),
                    JsonUtil.serializer()::writeValue
            );
        }

        int execute(ParseTask task) {
            try {
                byte[] source = task.source();
                var document = parse(task.uri(), source);
                writer.write(Envelope.of(document));
            } catch (ParserException exception) {
                writeParseErrors(exception);
                return 1;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return 0;
        }

        private void writeParseErrors(ParserException exception) {
            for (ParseError parseError : exception.getParseErrors()) {
                Envelope envelope = Envelope.of(parseError);
                try {
                    writer.write(envelope);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            }
        }

        private GherkinDocument parse(String uri, byte[] sourceBytes) throws ParserException {
            var source = sourceParser.parse(uri, sourceBytes);
            return gherkinDocumentParser.parse(source);
        }

        @Override
        public void close() throws IOException {
            writer.close();
        }
    }

    sealed interface ParseTask {

        String uri();

        String name();

        byte[] source();

        final class IOParseTask implements ParseTask {

            // Gherkin documents must have a uri, a random one will do.
            private final String uri = "gherkin-document:" + UUID.randomUUID();

            @Override
            public String uri() {
                return uri;
            }

            @Override
            public String name() {
                return "system-in";
            }

            @Override
            public byte[] source() {
                try {
                    return System.in.readAllBytes();
                } catch (IOException e) {
                    throw new RuntimeException("Could not read '%s'".formatted(name()), e);
                }
            }
        }

        final class FileParseTask implements ParseTask {

            private final Path file;

            FileParseTask(Path file) {
                this.file = file;
            }

            @Override
            public String uri() {
                return file.toUri().toString();
            }

            @Override
            public String name() {
                return file.toString();
            }

            @Override
            public byte[] source() {
                try {
                    return Files.readAllBytes(file);
                } catch (IOException e) {
                    throw new RuntimeException("Could not read '%s'".formatted(file), e);
                }
            }

        }
    }
}
