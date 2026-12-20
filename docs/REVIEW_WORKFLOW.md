# Stored batch review

The non-demo Results screen reads existing Room batches and plate entries. It
does not create batches, detections, source data or evidence; until another
workflow writes these records, the list is empty. Image evidence and export are
not connected.

An operator can search and filter the entries of a batch, select visible entries,
edit a plate, or approve/reject a linked result. A plate edit marks the linked
result as needing review. Decisions require a linked result; approval also
requires a nonblank plate. The result and its decision can be shared by multiple
batches. When a batch-specific manual plate differs from the shared result, the
screen warns that the shared decision is not reliable for that plate.

Violation types and address presets are entered manually; they are not automatic
or legal determinations. A newly entered violation's required database code is
an opaque local identifier, not an official violation code. An entry uses its own violation or address first, then
the batch default, then the legacy result field, if any. Applying the selected
overrides replaces both override fields for the selected entries; choosing the
default clears that override. Changing an address clears entry-specific GPS
coordinates. These settings are stored in Room, but are not yet wired to export.
