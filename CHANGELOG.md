## 0.6.0

1. Added support for the `list` and `map` types in the input and samplesheets blocks of the worksheet.
2. Added the `expand` option to the `fields` section in the `samplesheets` block. This can be used to annotate which lists should be expanded in the samplesheet. The default of this value is `false` so expansion no longer happens by default.

## 0.5.2

1. To prevent race conditions, the plugin now only parses the output files when the pipeline has been completed.

## 0.5.1

1. Some stability fixes on startup of the plugin (mainly considering defaults of parameters not being read correctly)
2. Empty lists on file transpose are now properly skipped instead of throwing an error
3. Fixed a NullPointerException when there is no `output` block in the worksheet
4. Fixed an issue where the `values` block didn't have proper access to the values from the `output` and `metrics` block

## 0.5.0

1. Made the `output` section of the worksheet optional. This is especially useful for pipelines that perform quality checking.
2. It's now possible to use all data fields in the `values` section of the worksheet. The name of the `input` object has also been changed to `data`
3. Fixed the vivar samplesheet to use `sample` in the `id` field and to filter out mitochondrial samples based on `sample` instead of `id`

## 0.4.1

1. Removed tag based include filters since that doesn't make sense anymore after splitting samplesheets per tag

## 0.4.0

1. Added a new worksheet field: `samplesheets_setting`. This field can be used to change the behaviour of the samplesheet creation. Currently this field only contains one options called `split_by` which can be used to specify a field to split on (for example on analysis tag)

## 0.3.0

1. Removed the hardcoded setup of samplesheet generation and migrated to a worksheet implementation to generate samplesheets. See the [worksheets](docs/worksheets.md) documentation for more information
2. Use `clusters` to get the amount of reads for rnafusion runs instead of the `yield_`
3. Resolved all configuration warnings
4. Removed the timestamp from the defaults samplesheets output directory

## 0.2.8

1. Set the default mouse binsize to 100 if the given binsize is not 100 or 500

## 0.2.7

1. Rnafusion samplesheets will now contain multiple entries of the same sample when fastq files from multiple lanes are created by nf-cmgg/preprocessing

## 0.2.6

1. Convert the fastq yield to a Long type instead of Integer to prevent integer overflows

## 0.2.5

1. `null` values won't be put in the samplesheet but will throw a warning instead
2. Add mouse data and remove mitochondrial data from the vivar samplesheet

## 0.2.4

1. Fixed samplesheets being empty in 0.2.3
2. Added a filter for rnafusion samplesheets. Samples with less than 1 million reads will now be put in a `nfcore_rnafusion_samplesheet_failed.yaml` file

## 0.2.3

Added `tissue` samples to the vivar samplesheet

## 0.2.2

Removed the `sex` field and added the `proband` field to the vivar samplesheet

## 0.2.1

Removed the filter step on `purpose` fields in the preprocssing samplesheets

## 0.2.0

This release adds full support for all diagnostic pipelines used until now

## 0.1.0

The first release of the plugin
