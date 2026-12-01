package io.cucumber.gherkin.cli;

import picocli.CommandLine;
import picocli.CommandLine.Command;

@Command(
        name = "gherkin",
        mixinStandardHelpOptions = true,
        headerHeading = "Work with Gherkin\n",
        versionProvider = VersionProvider.class,
        subcommands = {
                ParseCommand.class,
                FormatCommand.class
        }
)
final class GherkinCli {

    private GherkinCli() {
        /* no-op */
    }

    public static void main(String... args) {
        var commandLine = createCommandLine();
        var exitCode = commandLine.execute(args);
        System.exit(exitCode);
    }

    @SuppressWarnings("InstantiationOfUtilityClass")
    static CommandLine createCommandLine() {
        return new CommandLine(new GherkinCli())
                .setExecutionExceptionHandler(new PrintExceptionMessageHandler());
    }
}
