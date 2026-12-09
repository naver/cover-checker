package com.naver.nid.cover.checker;

import com.naver.nid.cover.checker.model.LineRange;
import com.naver.nid.cover.checker.model.NewCoverageCheckReport;
import com.naver.nid.cover.checker.model.NewCoveredFile;
import com.naver.nid.cover.parser.coverage.model.CoverageStatus;
import com.naver.nid.cover.parser.coverage.model.FileCoverageReport;
import com.naver.nid.cover.parser.coverage.model.LineCoverageReport;
import com.naver.nid.cover.parser.diff.model.Diff;
import com.naver.nid.cover.parser.diff.model.DiffSection;
import com.naver.nid.cover.parser.diff.model.Line;
import com.naver.nid.cover.parser.diff.model.ModifyType;
import org.junit.jupiter.api.Test;

import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NewCoverageCheckerTest {

    @Test
    public void coverCheckTest() {
        NewCoverageChecker checker = new NewCoverageChecker();

        List<Line> lines = Arrays.asList(
                Line.builder().lineNumber(1).type(ModifyType.ADD).build()
                , Line.builder().lineNumber(2).type(ModifyType.ADD).build());

        List<DiffSection> diffSectionList = Collections.singletonList(DiffSection.builder().lineList(lines).build());
        List<Diff> diffList = Collections.singletonList(Diff.builder().fileName(Paths.get("test.java")).diffSectionList(diffSectionList).build());


        LineCoverageReport lineCoverageReport = new LineCoverageReport();
        lineCoverageReport.setStatus(CoverageStatus.COVERED);
        lineCoverageReport.setLineNum(1);

        LineCoverageReport lineCoverageReport2 = new LineCoverageReport();
        lineCoverageReport2.setStatus(CoverageStatus.UNCOVERED);
        lineCoverageReport2.setLineNum(2);

        FileCoverageReport fileCoverageReport = new FileCoverageReport();
        fileCoverageReport.setType("java");
        fileCoverageReport.setFileName(Paths.get("test.java"));
        fileCoverageReport.setLineCoverageReportList(Arrays.asList(lineCoverageReport, lineCoverageReport2));
        List<FileCoverageReport> coverage = Collections.singletonList(fileCoverageReport);

        NewCoverageCheckReport newCoverageCheckReport = NewCoverageCheckReport.builder()
                .threshold(60)
                .totalNewLine(2)
                .coveredNewLine(1)
                .coveredFilesInfo(
                        Collections.singletonList(NewCoveredFile.builder()
                                .name(Paths.get("test.java"))
                                .addedLine(2)
                                .addedCoverLine(1)
                                .uncoveredLines(Collections.singletonList(2))
                                .build()))
                .build();

        NewCoverageCheckReport check = checker.check(coverage, diffList, 60, 0);
        assertEquals(newCoverageCheckReport, check);

    }

    @Test
    public void coverCheckTestForNonJava() {
        NewCoverageChecker checker = new NewCoverageChecker();

        List<Line> lines = Arrays.asList(
                Line.builder().lineNumber(1).type(ModifyType.ADD).build()
                , Line.builder().lineNumber(2).type(ModifyType.ADD).build());

        List<DiffSection> diffSectionList = Collections.singletonList(DiffSection.builder().lineList(lines).build());
        List<Diff> diffList = Collections.singletonList(Diff.builder().fileName(Paths.get("test.kt")).diffSectionList(diffSectionList).build());


        LineCoverageReport lineCoverageReport = new LineCoverageReport();
        lineCoverageReport.setStatus(CoverageStatus.COVERED);
        lineCoverageReport.setLineNum(1);

        LineCoverageReport lineCoverageReport2 = new LineCoverageReport();
        lineCoverageReport2.setStatus(CoverageStatus.UNCOVERED);
        lineCoverageReport2.setLineNum(2);

        FileCoverageReport fileCoverageReport = new FileCoverageReport();
        fileCoverageReport.setType("java");
        fileCoverageReport.setFileName(Paths.get("test.kt"));
        fileCoverageReport.setLineCoverageReportList(Arrays.asList(lineCoverageReport, lineCoverageReport2));
        List<FileCoverageReport> coverage = Collections.singletonList(fileCoverageReport);

        NewCoverageCheckReport newCoverageCheckReport = NewCoverageCheckReport.builder()
                .threshold(60)
                .totalNewLine(2)
                .coveredNewLine(1)
                .coveredFilesInfo(
                        Collections.singletonList(NewCoveredFile.builder()
                                .name(Paths.get("test.kt"))
                                .addedLine(2)
                                .addedCoverLine(1)
                                .uncoveredLines(Collections.singletonList(2))
                                .build()))
                .build();

        NewCoverageCheckReport check = checker.check(coverage, diffList, 60, 0);
        assertEquals(newCoverageCheckReport, check);
    }

    @Test
    public void coverCheckTestForMultiModule() {
        NewCoverageChecker checker = new NewCoverageChecker();

        List<Line> lines = Arrays.asList(
                Line.builder().lineNumber(1).type(ModifyType.ADD).build()
                , Line.builder().lineNumber(2).type(ModifyType.ADD).build());

        List<DiffSection> diffSectionList = Collections.singletonList(DiffSection.builder().lineList(lines).build());
        List<Diff> diffList = Arrays.asList(
                Diff.builder().fileName(Paths.get("Module1/src/main/kotlin/test.kt")).diffSectionList(diffSectionList).build(),
                Diff.builder().fileName(Paths.get("Module2/src/main/kotlin/test.kt")).diffSectionList(diffSectionList).build());


        LineCoverageReport lineCoverageReport = new LineCoverageReport();
        lineCoverageReport.setStatus(CoverageStatus.COVERED);
        lineCoverageReport.setLineNum(1);

        LineCoverageReport lineCoverageReport2 = new LineCoverageReport();
        lineCoverageReport2.setStatus(CoverageStatus.UNCOVERED);
        lineCoverageReport2.setLineNum(2);

        FileCoverageReport fileCoverageReport = new FileCoverageReport();
        fileCoverageReport.setType("kt");
        fileCoverageReport.setFileName(Paths.get("Module1/src/main/kotlin/test.kt"));
        fileCoverageReport.setLineCoverageReportList(Arrays.asList(lineCoverageReport, lineCoverageReport2));

        FileCoverageReport fileCoverageReport2 = new FileCoverageReport();
        fileCoverageReport2.setType("kt");
        fileCoverageReport2.setFileName(Paths.get("Module2/src/main/kotlin/test.kt"));
        fileCoverageReport2.setLineCoverageReportList(Arrays.asList(lineCoverageReport, lineCoverageReport2));

        List<FileCoverageReport> coverage = Arrays.asList(fileCoverageReport, fileCoverageReport2);

        NewCoverageCheckReport newCoverageCheckReport = NewCoverageCheckReport.builder()
                .threshold(60)
                .totalNewLine(4)
                .coveredNewLine(2)
                .coveredFilesInfo(
                        Arrays.asList(NewCoveredFile.builder()
                                        .name(Paths.get("Module2/src/main/kotlin/test.kt"))
                                        .addedLine(2)
                                        .addedCoverLine(1)
                                        .uncoveredLines(Collections.singletonList(2))
                                        .build(),
                                NewCoveredFile.builder()
                                        .name(Paths.get("Module1/src/main/kotlin/test.kt"))
                                        .addedLine(2)
                                        .addedCoverLine(1)
                                        .uncoveredLines(Collections.singletonList(2))
                                        .build()))
                .build();

        NewCoverageCheckReport check = checker.check(coverage, diffList, 60, 0);
        assertEquals(newCoverageCheckReport, check);
    }

    @Test
    public void coverCheckTestForWindowPath() {
        NewCoverageChecker checker = new NewCoverageChecker();

        List<Line> lines = Arrays.asList(
                Line.builder().lineNumber(1).type(ModifyType.ADD).build()
                , Line.builder().lineNumber(2).type(ModifyType.ADD).build());

        List<DiffSection> diffSectionList = Collections.singletonList(DiffSection.builder().lineList(lines).build());
        List<Diff> diffList = Collections.singletonList(Diff.builder().fileName(Paths.get("src\\main\\com\\naver\\nid\\test.kt")).diffSectionList(diffSectionList).build());


        LineCoverageReport lineCoverageReport = new LineCoverageReport();
        lineCoverageReport.setStatus(CoverageStatus.COVERED);
        lineCoverageReport.setLineNum(1);

        LineCoverageReport lineCoverageReport2 = new LineCoverageReport();
        lineCoverageReport2.setStatus(CoverageStatus.UNCOVERED);
        lineCoverageReport2.setLineNum(2);

        FileCoverageReport fileCoverageReport = new FileCoverageReport();
        fileCoverageReport.setType("kt");
        fileCoverageReport.setFileName(Paths.get("src\\main\\com\\naver\\nid\\test.kt"));
        fileCoverageReport.setLineCoverageReportList(Arrays.asList(lineCoverageReport, lineCoverageReport2));
        List<FileCoverageReport> coverage = Collections.singletonList(fileCoverageReport);

        NewCoverageCheckReport newCoverageCheckReport = NewCoverageCheckReport.builder()
                .threshold(60)
                .totalNewLine(2)
                .coveredNewLine(1)
                .coveredFilesInfo(
                        Collections.singletonList(NewCoveredFile.builder()
                                .name(Paths.get("src\\main\\com\\naver\\nid\\test.kt"))
                                .addedLine(2)
                                .addedCoverLine(1)
                                .uncoveredLines(Collections.singletonList(2))
                                .build()))
                .build();

        NewCoverageCheckReport check = checker.check(coverage, diffList, 60, 0);
        assertEquals(newCoverageCheckReport, check);
    }

    @Test
    public void coverCheckCollectsAndGroupsUncoveredLinesWithDiffPath() {
        NewCoverageChecker checker = new NewCoverageChecker();

        List<Line> lines = Arrays.asList(
                Line.builder().lineNumber(1).type(ModifyType.ADD).body("int covered = 1;").build(),
                Line.builder().lineNumber(2).type(ModifyType.ADD).body("if (flag) {").build(),
                Line.builder().lineNumber(3).type(ModifyType.ADD).body("    doFirst();").build(),
                Line.builder().lineNumber(4).type(ModifyType.ADD).body("}").build(),
                Line.builder().lineNumber(5).type(ModifyType.ADD).body("int cond = flag ? 1 : 0;").build(),
                Line.builder().lineNumber(6).type(ModifyType.ADD).body("// comment").build(),
                Line.builder().lineNumber(7).type(ModifyType.ADD).body("doSingle();").build(),
                Line.builder().lineNumber(8).type(ModifyType.ADD).body("").build(),
                Line.builder().lineNumber(9).type(ModifyType.ADD).body("doTailA();").build(),
                Line.builder().lineNumber(10).type(ModifyType.ADD).body("doTailB();").build());

        List<DiffSection> diffSectionList = Collections.singletonList(DiffSection.builder().lineList(lines).build());
        List<Diff> diffList = Collections.singletonList(
                Diff.builder().fileName(Paths.get("module-a/src/main/java/com/naver/nid/Foo.java"))
                        .diffSectionList(diffSectionList)
                        .build());

        FileCoverageReport fileCoverageReport = new FileCoverageReport();
        fileCoverageReport.setType("java");
        fileCoverageReport.setFileName(Paths.get("com/naver/nid/Foo.java"));
        fileCoverageReport.setLineCoverageReportList(Arrays.asList(
                lineCoverage(1, CoverageStatus.COVERED),
                lineCoverage(2, CoverageStatus.UNCOVERED),
                lineCoverage(3, CoverageStatus.UNCOVERED),
                lineCoverage(4, CoverageStatus.UNCOVERED),
                lineCoverage(5, CoverageStatus.CONDITION),
                lineCoverage(6, CoverageStatus.NOTHING),
                lineCoverage(7, CoverageStatus.UNCOVERED),
                lineCoverage(9, CoverageStatus.UNCOVERED),
                lineCoverage(10, CoverageStatus.UNCOVERED)));

        NewCoverageCheckReport check = checker.check(Collections.singletonList(fileCoverageReport), diffList, 60, 0);
        assertEquals(1, check.getCoveredFilesInfo().size());

        NewCoveredFile coveredFile = check.getCoveredFilesInfo().get(0);
        assertEquals(Paths.get("module-a/src/main/java/com/naver/nid/Foo.java"), coveredFile.getName());
        assertEquals(8, coveredFile.getAddedLine());
        assertEquals(2, coveredFile.getAddedCoverLine());
        assertEquals(Arrays.asList(2, 3, 4, 7, 9, 10), coveredFile.getUncoveredLines());
        assertEquals(Arrays.asList(
                new LineRange(2, 4),
                new LineRange(7, 7),
                new LineRange(9, 10)), coveredFile.getUncoveredLineRanges());

        Map<Integer, String> expectedContents = new HashMap<>();
        expectedContents.put(2, "if (flag) {");
        expectedContents.put(3, "    doFirst();");
        expectedContents.put(4, "}");
        expectedContents.put(7, "doSingle();");
        expectedContents.put(9, "doTailA();");
        expectedContents.put(10, "doTailB();");
        assertEquals(expectedContents, coveredFile.getUncoveredLineContents());
    }

    @Test
    public void lineRangeGroupContiguousEdgeCases() {
        assertEquals(Collections.emptyList(), LineRange.groupContiguous(null));
        assertEquals(Collections.emptyList(), LineRange.groupContiguous(Collections.emptyList()));
        assertEquals(Collections.emptyList(), LineRange.groupContiguous(Collections.singletonList(null)));
        assertEquals(Collections.singletonList(new LineRange(5, 5)),
                LineRange.groupContiguous(Collections.singletonList(5)));
        assertEquals(Arrays.asList(new LineRange(2, 4), new LineRange(8, 9)),
                LineRange.groupContiguous(Arrays.asList(9, 3, null, 2, 8, 3, 4)));
    }

    private LineCoverageReport lineCoverage(int lineNum, CoverageStatus status) {
        LineCoverageReport report = new LineCoverageReport();
        report.setLineNum(lineNum);
        report.setStatus(status);
        return report;
    }
}