# gherkin-cli

Commandline interface to work with Gherkin documents.

## Usage

See: `gherkin --help`

### Parse

See: `gherkin parse --help`

Use `gherkin parse path/to/example.feature` to parse a single feature file or
use `gherkin parse path/to/features` to parse a whole directory.

For more information see [`cucumber/gherkin`](https://github.com/cucumber/gherkin)

### Format

See: `gherkin format --help`

Use `gherkin format path/to/example.feature` to format a single feature file or
use `gherkin format path/to/features` to format a whole directory. The `--check`
option can be used check the expected output.

For more information see [`cucumber/gherkin-formatter`](https://github.com/cucumber/gherkin-formatter)

## Installation

You can install `gherkin` using the package manager of your choice:

| Package manager                                                               | Platform | Installation                                  | Completions |
|-------------------------------------------------------------------------------|----------|-----------------------------------------------|-------------|
| **[Snap](https://snapcraft.io/gherkin)**                            | 🐧       | `snap install gherkin`              | Bash / Zsh  |
| **[Homebrew](https://github.com/cucumber/homebrew-tap)**                      | 🍎 🐧    | `brew install cucumber/tap/gherkin` | ️            |
| **[Chocolatey](https://community.chocolatey.org/packages/gherkin)** | 🪟       | `choco install gherkin`             |             |

The application ships with a completions file for bash and zsh. They're
automatically enabled when installed through Snap. Please let me know if you
know how to enable completions for Homebrew. 
