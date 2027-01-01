import logging
import unittest
from uuid import UUID

from engineering_platform.audit import Event, new_correlation_id, record


class AuditTest(unittest.TestCase):
    def test_only_allowlisted_event_and_random_id_are_logged(self):
        logger = logging.getLogger("test.platform.audit")
        correlation_id = new_correlation_id()
        self.assertIsInstance(correlation_id, UUID)
        with self.assertLogs(logger, level="INFO") as captured:
            record(logger, Event.ROUTING_SUCCEEDED, correlation_id)
        self.assertEqual(
            [f"INFO:test.platform.audit:event=routing_succeeded correlation_id={correlation_id}"],
            captured.output,
        )

    def test_untrusted_event_and_id_are_rejected(self):
        logger = logging.getLogger("test.platform.audit")
        with self.assertRaises(ValueError):
            record(logger, "secret text", new_correlation_id())
        with self.assertRaises(ValueError):
            record(logger, Event.ROUTING_FAILED, "secret text")


if __name__ == "__main__":
    unittest.main()
