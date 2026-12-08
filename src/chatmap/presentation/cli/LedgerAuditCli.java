package chatmap.presentation.cli;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

import chatmap.app.bootstrap.ChatMapPaths.ParsedArguments;
import chatmap.application.service.LedgerAuditService;
import chatmap.domain.LedgerVerification;
import chatmap.presentation.cli.CliBootstrap.CliContext;

/** Verifies the hash-chained worker-lifecycle ledger or exports it for a third party. */
public final class LedgerAuditCli {
    private static final String usage =
            "Usage: ledgerAudit [--home <directory>] verify | export <new-file>";

    private LedgerAuditCli() {
    }

    public static void main(String[] args) {
        ParsedArguments parsedArguments = CliBootstrap.parseOrExit(args, usage);
        try {
            System.exit(run(parsedArguments, System.out));
        } catch (IllegalArgumentException exception) {
            System.err.println(exception.getMessage());
            CliBootstrap.exitWithUsage(usage);
        } catch (Exception exception) {
            System.err.println("Ledger audit failed: " + exception.getMessage());
            System.exit(2);
        }
    }

    static int run(ParsedArguments parsedArguments, PrintStream out) throws IOException {
        List<String> command = parsedArguments.remainingArgs();
        if (command.equals(List.of("verify"))) {
            try (CliContext context = CliBootstrap.open(parsedArguments)) {
                LedgerVerification verification = context.services().ledgerAuditService().verify();
                out.print(format(verification));
                return verification.passed() ? 0 : 1;
            }
        }
        if (command.size() == 2 && command.get(0).equals("export")) {
            Path exportFile = Path.of(command.get(1)).toAbsolutePath().normalize();
            if (Files.exists(exportFile)) {
                throw new IllegalArgumentException("Export file already exists: " + exportFile);
            }
            try (CliContext context = CliBootstrap.open(parsedArguments)) {
                LedgerAuditService audit = context.services().ledgerAuditService();
                Files.writeString(exportFile, audit.export(), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
                LedgerVerification verification = audit.verify();
                out.print("exported=" + exportFile + "\n" + format(verification));
                return verification.passed() ? 0 : 1;
            }
        }
        throw new IllegalArgumentException(usage);
    }

    static String format(LedgerVerification verification) {
        StringBuilder output = new StringBuilder("LEDGER VERIFICATION ")
                .append(verification.passed() ? "PASSED" : "FAILED").append('\n')
                .append("entries=").append(verification.entries()).append('\n')
                .append("backfilled=").append(verification.backfilledEntries()).append('\n')
                .append("head=").append(verification.headHash()).append('\n')
                .append("problems=").append(verification.problems().size()).append('\n');
        verification.problems().forEach(problem -> output.append("  ").append(problem).append('\n'));
        return output.toString();
    }
}
