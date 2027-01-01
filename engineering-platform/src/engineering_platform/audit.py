"""Restricted diagnostic events that cannot carry prompts or provider errors."""

import logging
from enum import Enum
from uuid import UUID, uuid4


class Event(Enum):
    PROVIDER_DISCOVERY_STARTED = "provider_discovery_started"
    PROVIDER_DISCOVERY_SUCCEEDED = "provider_discovery_succeeded"
    PROVIDER_DISCOVERY_FAILED = "provider_discovery_failed"
    ROUTING_SUCCEEDED = "routing_succeeded"
    ROUTING_FAILED = "routing_failed"


def new_correlation_id() -> UUID:
    return uuid4()


def record(logger: logging.Logger, event: Event, correlation_id: UUID) -> None:
    if not isinstance(event, Event) or type(correlation_id) is not UUID:
        raise ValueError("Audit records require a known event and UUID")
    logger.info("event=%s correlation_id=%s", event.value, correlation_id)
