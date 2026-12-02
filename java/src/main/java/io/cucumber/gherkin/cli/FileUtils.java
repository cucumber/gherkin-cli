package io.cucumber.gherkin.cli;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.FileVisitor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static java.nio.file.Files.exists;
import static java.nio.file.Files.isDirectory;

final class FileUtils {

    static boolean isFeatureFile(Path path) {
        return path.getFileName().toString().endsWith(".feature");
    }

    /**
     * Returns a distinct set of files containing the files from
     * {@code paths} and the all files recursively contained in the directories
     * from {@code paths} that match the given {@code filter}.
     */
    static Stream<Path> findFiles(List<Path> paths, Predicate<Path> filter) {
        return paths.stream().flatMap(path -> {
            if (!exists(path)) {
                throw new RuntimeException(path + ": does not exist");
            } else if (isDirectory(path)) {
                return filesInDirectory(path, filter);
            } else {
                return Stream.of(path);
            }
        }).distinct();
    }

    private static Stream<Path> filesInDirectory(Path file, Predicate<Path> filter) {
        var found = new ArrayList<Path>();
        try {
            Files.walkFileTree(file, new FileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (attrs.isRegularFile() && filter.test(file)) {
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

    private FileUtils() {
        /* no-op */
    }
}
