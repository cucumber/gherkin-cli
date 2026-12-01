package io.cucumber.gherkin.cli;

import picocli.CommandLine;

class PrintExceptionMessageHandler implements CommandLine.IExecutionExceptionHandler {

    @Override
    public int handleExecutionException(Exception ex, CommandLine cmd, CommandLine.ParseResult parseResult) {
        cmd.getErr().println(cmd.getColorScheme().errorText(ex.getMessage()));

        if (cmd.getExitCodeExceptionMapper() != null) {
            return cmd.getExitCodeExceptionMapper().getExitCode(ex);
        } else {
            return cmd.getCommandSpec().exitCodeOnExecutionException();
        }
    }
}