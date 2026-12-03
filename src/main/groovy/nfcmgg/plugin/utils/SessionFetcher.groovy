/*
 * Copyright 2026, Center for Medical Genetics Ghent
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package nfcmgg.plugin.utils

import java.nio.file.Path

import groovy.util.logging.Slf4j
import groovy.transform.CompileDynamic

import nextflow.Session
import nextflow.Nextflow

/**
 * Common utilities for fetching session information
 */
@Slf4j
@CompileDynamic
class SessionFetcher {

    static Path getOutdir(Session session) {
        String outdirString = session?.params?.get('outdir', null)
        Path outdir = outdirString ? Nextflow.file(outdirString) as Path : null
        if (outdir == null) {
            outdir = session?.workDir
            log.warn("No outdir specified, using work directory at $outdir instead")
        }
        return outdir
    }

    static Path getSamplesheetOutdir(Session session) {
        return getOutdir(session).resolve('samplesheets')
    }

    static List<Map<String, Object>> getInputSamplesheetList(Session session) {
        Object samplesheetLocation = session?.params?.get('input', null)
        if (!samplesheetLocation) {
            return []
        }
        Path samplesheetPath
        if (samplesheetLocation in String) {
            samplesheetPath = Nextflow.file(samplesheetLocation) as Path
        } else if (samplesheetLocation in Path) {
            samplesheetPath = samplesheetLocation as Path
        } else {
            log.error('Invalid input for samplesheet location')
            return []
        }
        List<Map<String, Object>> samplesheetList = FilesHelper.readFile(samplesheetPath)
        // Add samples from flowcells to samplesheet input (only applicable for preprocessing)
        List<Map<String, Object>> flowcellSamples = []
        samplesheetList?.each { entry ->
            String sampleInfo = entry.get('sample_info', null)
            if (!sampleInfo) {
                return
            }
            flowcellSamples.addAll(FilesHelper.readFile(Nextflow.file(sampleInfo) as Path))
        }
        return samplesheetList + flowcellSamples
    }

}
