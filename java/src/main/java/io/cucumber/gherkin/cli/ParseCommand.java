package io.cucumber.gherkin.cli;

import picocli.CommandLine;

import java.util.concurrent.Callable;

@CommandLine.Command(
        name = "parse",
        description = "Parse Gherkin documents.",
        mixinStandardHelpOptions = true
)
final class ParseCommand implements Callable<Integer> {
    @Override
    public Integer call() throws Exception {
        return 0;
    }
}
