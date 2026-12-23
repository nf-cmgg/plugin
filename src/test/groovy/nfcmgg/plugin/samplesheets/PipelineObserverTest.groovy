/* groovylint-disable JUnitPublicNonTestMethod, MethodName */
package nfcmgg.plugin.samplesheets

import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

import groovy.transform.CompileDynamic
import nextflow.Session
import nextflow.script.ScriptBinding
import nextflow.trace.event.FilePublishEvent
import org.yaml.snakeyaml.Yaml
import spock.lang.Specification
import spock.lang.TempDir

import nfcmgg.plugin.worksheet.Worksheet

/**
 * Unit tests for {@link PipelineObserver} event buffering and completion processing.
 */
@CompileDynamic
class PipelineObserverTest extends Specification {

    private static final String WORKSHEET_YAML = '''
name: test/pipeline
id_field: sample
input:
  sample:
output:
  fastq_1:
    pattern: '.*_R1_\\d+\\.fastq\\.gz$'
  fastq_2:
    pattern: '.*_R2_\\d+\\.fastq\\.gz$'
metrics:
  clusters:
    pattern: '.*_SAV_data$'
    subpath: 'metrics.tsv'
    filetype: tsv
    id: Sample
    field: clusters
samplesheets:
  - name: out.yaml
    fields:
      sample:
      fastq_1:
        expand: true
      fastq_2:
        expand: true
      clusters:
        type: integer
'''

    @TempDir
    private Path tempDir

    void 'buffers file publish events until onFlowComplete'() {
        given:
        Path outdir = tempDir.resolve('out')
        Path sheetsDir = tempDir.resolve('sheets')
        Path inputFile = writeInputYaml([
            [sample: 'S1']
        ])
        PipelineObserver observer = newObserver(outdir, sheetsDir, inputFile, true)
        Path fastq1 = outdir.resolve('S1_R1_001.fastq.gz')

        when:
        observer.onFilePublish(null)
        observer.onFilePublish(new FilePublishEvent(null, null))
        observer.onFilePublish(new FilePublishEvent(tempDir.resolve('src'), fastq1))

        then:
        observer.publishEvents.size() == 2
        observer.entries.isEmpty()
        !Files.exists(sheetsDir.resolve('out.yaml'))

        when:
        observer.onFlowComplete()

        then:
        observer.publishEvents.isEmpty()
        observer.entries.containsKey('S1')
        List<Map<String, Object>> rows = new Yaml()
            .load(sheetsDir.resolve('out.yaml').text) as List<Map<String, Object>>
        rows.size() == 1
        rows[0].sample == 'S1'
        rows[0].fastq_1 == fastq1.toUriString()
    }

    void 'processes concurrent file publish events without losing entries'() {
        given:
        Path outdir = tempDir.resolve('out')
        Path sheetsDir = tempDir.resolve('sheets')
        Path inputFile = writeInputYaml([
            [sample: 'SAMPLE1']
        ])
        PipelineObserver observer = newObserver(outdir, sheetsDir, inputFile, true)
        int pairCount = 20
        ExecutorService pool = Executors.newFixedThreadPool(8)
        CountDownLatch startLatch = new CountDownLatch(1)
        CountDownLatch doneLatch = new CountDownLatch(pairCount * 2)

        when:
        (1..pairCount).each { int idx ->
            String lane = String.format('%03d', idx)
            Path r1 = outdir.resolve("SAMPLE1_R1_${lane}.fastq.gz")
            Path r2 = outdir.resolve("SAMPLE1_R2_${lane}.fastq.gz")
            pool.submit({
                startLatch.await()
                observer.onFilePublish(new FilePublishEvent(tempDir, r1))
                doneLatch.countDown()
            } as Runnable)
            pool.submit({
                startLatch.await()
                observer.onFilePublish(new FilePublishEvent(tempDir, r2))
                doneLatch.countDown()
            } as Runnable)
        }
        startLatch.countDown()
        doneLatch.await()
        pool.shutdown()
        observer.onFlowComplete()

        then:
        List<Map<String, Object>> rows = new Yaml()
            .load(sheetsDir.resolve('out.yaml').text) as List<Map<String, Object>>
        rows.size() == pairCount
        rows.collect { Map<String, Object> row -> row.fastq_1 as String }.toSet().size() == pairCount
        rows.collect { Map<String, Object> row -> row.fastq_2 as String }.toSet().size() == pairCount
    }

    void 'reads metrics at onFlowComplete and continues when a metric file fails'() {
        given:
        Path outdir = tempDir.resolve('out')
        Path sheetsDir = tempDir.resolve('sheets')
        Path inputFile = writeInputYaml([
            [sample: 'S1'],
            [sample: 'S2']
        ])
        PipelineObserver observer = newObserver(outdir, sheetsDir, inputFile, true)
        Path badMetricsDir = outdir.resolve('bad_SAV_data')
        Path goodMetricsDir = outdir.resolve('good_SAV_data')
        Files.createDirectories(badMetricsDir)
        Files.createDirectories(goodMetricsDir)
        // Directory in place of metrics.tsv triggers WorksheetException inside metric.convert
        Files.createDirectories(badMetricsDir.resolve('metrics.tsv'))

        when:
        observer.onFilePublish(new FilePublishEvent(tempDir, badMetricsDir))
        observer.onFilePublish(new FilePublishEvent(tempDir, goodMetricsDir))
        observer.onFilePublish(new FilePublishEvent(tempDir, outdir.resolve('S2_R1_001.fastq.gz')))
        // Populate the good metric file after onFilePublish to verify deferred reading in onFlowComplete
        goodMetricsDir.resolve('metrics.tsv').text = 'Sample\tclusters\nS2\t4200\n'
        observer.onFlowComplete()

        then:
        List<Map<String, Object>> rows = new Yaml()
            .load(sheetsDir.resolve('out.yaml').text) as List<Map<String, Object>>
        rows.size() == 1
        rows[0].sample == 'S2'
        rows[0].clusters == 4200
        rows[0].fastq_1 == outdir.resolve('S2_R1_001.fastq.gz').toUriString()
    }

    void 'does not process events or publish samplesheets when session failed'() {
        given:
        Path outdir = tempDir.resolve('out')
        Path sheetsDir = tempDir.resolve('sheets')
        Path inputFile = writeInputYaml([
            [sample: 'S1']
        ])
        PipelineObserver observer = newObserver(outdir, sheetsDir, inputFile, false)
        observer.onFilePublish(new FilePublishEvent(tempDir, outdir.resolve('S1_R1_001.fastq.gz')))

        when:
        observer.onFlowComplete()

        then:
        observer.publishEvents.size() == 1
        observer.entries.isEmpty()
        !Files.exists(sheetsDir.resolve('out.yaml'))
    }

    private PipelineObserver newObserver(Path outdir, Path sheetsDir, Path inputFile, boolean success) {
        Path worksheetFile = tempDir.resolve('worksheet.yml')
        worksheetFile.text = WORKSHEET_YAML
        Worksheet worksheet = new Worksheet(worksheetFile)

        Session session = Stub(Session) {
            getParams() >> new ScriptBinding.ParamsMap([
                outdir: outdir.toString(),
                input: inputFile.toString()
            ])
            isSuccess() >> success
        }

        PipelineObserver observer = new PipelineObserver(sheetsDir, worksheet)
        observer.onFlowCreate(session)
        observer.onFlowBegin()
        return observer
    }

    private Path writeInputYaml(List<Map<String, Object>> entries) {
        Path inputFile = tempDir.resolve('input.yaml')
        inputFile.text = new Yaml().dump(entries)
        return inputFile
    }

}
