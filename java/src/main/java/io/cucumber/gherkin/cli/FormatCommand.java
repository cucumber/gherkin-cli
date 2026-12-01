package io.cucumber.gherkin.cli;

import io.cucumber.gherkin.GherkinDocumentParser;
import io.cucumber.gherkin.ParserException;
import io.cucumber.gherkin.SourceParser;
import io.cucumber.gherkin.cli.FormatCommand.FormatTask.FileFormatTask;
import io.cucumber.gherkin.cli.FormatCommand.FormatTask.IOFormatTask;
import io.cucumber.gherkin.formatter.GherkinDocumentFormatter;
import io.cucumber.messages.types.GherkinDocument;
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
import java.nio.file.FileVisitResult;
import java.nio.file.FileVisitor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static java.nio.file.Files.isDirectory;
import static java.nio.file.Files.newOutputStream;
import static java.util.Collections.emptyList;

@Command(
        name = "format",
        description = "Format Gherkin documents.",
        mixinStandardHelpOptions = true
)
final class FormatCommand implements Callable<Integer> {

    @Spec
    private CommandSpec spec;

    @Parameters(
            arity = "0..*",
            index = "0",
            paramLabel = "files",
            description = "The input files and or directories containing Gherkin documents." +
                    "Only files in directories ending with .feature are reformatted." +
                    "Explicitly provided files are always formatted."
    )
    private @Nullable List<Path> files;

    @Option(
            names = "--check",
            arity = "0",
            description = "Check if reformatting would occur without making changes." +
                    "The command will return exit code 1."
    )
    private boolean check;

    @Override
    public Integer call() {
        var executor = new FormatTaskExecutor();
        return formatTasks().stream()
                .mapToInt(executor::execute)
                .max()
                .orElse(0);
    }

    private List<FormatTask> formatTasks() {
        if (files == null) {
            return List.of(new IOFormatTask());
        }

        return files().stream()
                .flatMap(this::collectFiles)
                .distinct()
                .map(file -> (FormatTask) new FileFormatTask(file))
                .toList();
    }

    private Stream<Path> collectFiles(Path file) {
        if (!Files.exists(file)) {
            throw new RuntimeException(file + ": does not exist");
        } else if (isDirectory(file)) {
            return find(file, FormatCommand::isFeatureFile);
        } else {
            return Stream.of(file);
        }
    }

    private List<Path> files() {
        if (files == null) {
            return emptyList();
        }
        return files;
    }

    private static Stream<Path> find(Path file, Predicate<Path> filter) {
        var found = new ArrayList<Path>();
        try {
            Files.walkFileTree(file, new FileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (attrs.isRegularFile() &&  filter.test(file)) {
                        found.add(file);
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc) {
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path dir, IOException exc) {
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            throw new RuntimeException("Could not read files in '%s'".formatted(file), e);
        }
        return found.stream();
    }

    private void logNotPropertyFormatted(String sourceName) {
        CommandLine cmd = spec.commandLine();
        cmd.getErr().println(cmd.getColorScheme().errorText(sourceName + ": was not properly formatted"));
    }

    private void logNotAValidFeature(String sourceName) {
        CommandLine cmd = spec.commandLine();
        cmd.getErr().println(cmd.getColorScheme().errorText(sourceName + ": was not a valid feature file"));
    }

    private void logCouldNotWrite(String sourceName) {
        CommandLine cmd = spec.commandLine();
        cmd.getErr().println(cmd.getColorScheme().errorText(sourceName + ": could not write formatted feature to file"));
    }

    private static boolean isFeatureFile(Path path) {
        return path.getFileName().toString().endsWith(".feature");
    }

    private final class FormatTaskExecutor {
        private final SourceParser sourceParser;
        private final GherkinDocumentParser gherkinDocumentParser;
        private final GherkinDocumentFormatter gherkinDocumentFormatter;

        private FormatTaskExecutor() {
            this.sourceParser = SourceParser.builder().build();
            this.gherkinDocumentParser = GherkinDocumentParser.builder().build();
            this.gherkinDocumentFormatter = GherkinDocumentFormatter.builder().build();
        }

        int execute(FormatTask formatTask) {
            try {
                byte[] source = formatTask.source();
                var document = parse(formatTask.uri(), source);
                byte[] formatted = format(document);
                boolean changed = !Arrays.equals(formatted, source);
                if (check) {
                    if (changed) {
                        logNotPropertyFormatted(formatTask.name());
                        return 1;
                    }
                } else {
                    // Always write to standard out.
                    if (changed || formatTask instanceof IOFormatTask) {
                        try (var out = formatTask.destination()) {
                            out.write(formatted);
                        }
                    }
                }
            } catch (ParserException e) {
                logNotAValidFeature(formatTask.name());
                return 1;
            } catch (IOException e) {
                logCouldNotWrite(formatTask.name());
                return 1;
            }
            return 0;
        }

        private GherkinDocument parse(String uri, byte[] sourceBytes) throws ParserException {
            var source = sourceParser.parse(uri, sourceBytes);
            return gherkinDocumentParser.parse(source);
        }

        private byte[] format(GherkinDocument document) {
            var output = new ByteArrayOutputStream();
            gherkinDocumentFormatter.formatTo(document, output);
            return output.toByteArray();
        }
    }

    sealed interface FormatTask {

        String uri();

        String name();

        byte[] source();

        OutputStream destination();

        final class IOFormatTask implements FormatTask {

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

            @Override
            public OutputStream destination() {
                return new NonClosingOutputStream(System.out);
            }
        }

        final class FileFormatTask implements FormatTask {
            private final Path file;

            FileFormatTask(Path file) {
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

            @Override
            public OutputStream destination() {
                try {
                    return newOutputStream(file, StandardOpenOption.TRUNCATE_EXISTING);
                } catch (IOException e) {
                    throw new RuntimeException("Could not open '%s' for writing".formatted(file.toUri()), e);
                }
            }
        }
    }
}
