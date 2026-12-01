package io.cucumber.gherkin.cli;

import io.cucumber.gherkin.GherkinDocumentParser;
import io.cucumber.gherkin.ParserException;
import io.cucumber.gherkin.SourceParser;
import io.cucumber.gherkin.cli.FormatCommand.FormatOperation.FileFormatOperation;
import io.cucumber.gherkin.cli.FormatCommand.FormatOperation.IOFormatOperation;
import io.cucumber.gherkin.formatter.GherkinDocumentFormatter;
import io.cucumber.messages.types.GherkinDocument;
import io.cucumber.messages.types.Source;
import org.jspecify.annotations.Nullable;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.Spec;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;

@Command(
        name = "format",
        description = "Formats Gherkin documents",
        mixinStandardHelpOptions = true
)
final class FormatCommand implements Callable<Integer> {

    @Parameters(
            index = "0",
            paramLabel = "files",
            description = "The input files containing Gherkin Documents"
    )
    private @Nullable List<Path> files;

    @Option(
            names = "--check",
            arity = "0..1",
            description = ""
    )
    private boolean check = false;

    @Override
    public Integer call() {




        var documentParser = GherkinDocumentParser.builder().build();
        var formatter = GherkinDocumentFormatter.builder().build();

        for (FormatOperation formatOperation : formatOperations()) {
            try {
                var source = formatOperation.source();
                var document = documentParser.parse(source);
                if (check) {
                    var output = new ByteArrayOutputStream();
                    formatter.formatTo(document, output);
                    if (source.getData().equals(output.toString(StandardCharsets.UTF_8))) {
                        return 1;
                    }
                } else {
                    formatter.formatTo(document, formatOperation.destination());
                }

            } catch (ParserException e) {
                throw new RuntimeException("'%s' was not a valid feature file\n%s".formatted(formatOperation.sourceName(), e.getMessage()));
            }
        }
        return 0;
    }


    private List<FormatOperation> formatOperations() {
        var sourceParser = SourceParser.builder().build();
        if (files == null) {
            return List.of(new IOFormatOperation(sourceParser));
        }
        return files.stream().map(file -> {
            if (!Files.exists(file)) {
                throw new RuntimeException("File '%s' does not exist".formatted(file));
            }
            return (FormatOperation) new FileFormatOperation(sourceParser, file);
        }).toList();
    }

    sealed interface FormatOperation {

        String sourceName();

        Source source();

        OutputStream destination();

        final class IOFormatOperation implements FormatOperation {
            private final SourceParser sourceParser;

            public IOFormatOperation(SourceParser sourceParser) {
                this.sourceParser = sourceParser;
            }

            @Override
            public String sourceName() {
                return "system-in";
            }

            @Override
            public Source source() {
                try {
                    // Randomly generated id, should work fine here.
                    var uri = "gherkin-document:" + UUID.randomUUID();
                    return sourceParser.parse(uri, System.in);
                } catch (IOException e) {
                    throw new RuntimeException("Could not read '%s'".formatted(sourceName()), e);
                }
            }

            @Override
            public OutputStream destination() {
                return System.out;
            }
        }

        final class FileFormatOperation implements FormatOperation {
            private final SourceParser sourceParser;
            private final Path file;

            public FileFormatOperation(SourceParser sourceParser, Path file) {
                this.sourceParser = sourceParser;
                this.file = file;
            }

            @Override
            public String sourceName() {
                return file.toString();
            }

            @Override
            public Source source() {
                try {
                    return sourceParser.parse(file);
                } catch (IOException e) {
                    throw new RuntimeException("Could not read '%s'".formatted(file), e);
                }
            }

            @Override
            public OutputStream destination() {
                try {
                    return Files.newOutputStream(file, StandardOpenOption.TRUNCATE_EXISTING);
                } catch (IOException e) {
                    throw new RuntimeException("Could not open '%s' for writing".formatted(file.toUri()), e);
                }
            }
        }
    }

}
