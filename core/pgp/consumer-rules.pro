# core:pgp now only holds SecurityUtil (credential encryption).
# Keep generic/annotation metadata that Gson-persisted models elsewhere depend on.
-keepattributes Signature,*Annotation*
