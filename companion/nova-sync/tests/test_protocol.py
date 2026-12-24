import unittest

from nova_sync.protocol import decrypt_payload, encrypt_payload


class ProtocolTest(unittest.TestCase):
    def test_encrypt_decrypt_roundtrip(self) -> None:
        payload = {
            "device": "redmi-note-13-pro-plus",
            "reminders": [
                {
                    "id": 42,
                    "title": "Carry maths book",
                    "scheduled_at_millis": 1766583000000,
                    "timezone_id": "Asia/Kolkata",
                    "is_completed": False,
                    "repeat_state": "ALERTING",
                    "schedule_generation": 1,
                }
            ],
        }
        token = encrypt_payload(payload, "test-shared-secret")
        decoded = decrypt_payload(token, "test-shared-secret")
        self.assertEqual(decoded, payload)

    def test_tampered_packet_rejected(self) -> None:
        token = bytearray(encrypt_payload({"reminders": []}, "secret-a"))
        token[-5] ^= 0xFF
        with self.assertRaises(ValueError):
            decrypt_payload(bytes(token), "secret-a")

    def test_wrong_secret_rejected(self) -> None:
        token = encrypt_payload({"reminders": []}, "secret-a")
        with self.assertRaises(ValueError):
            decrypt_payload(token, "secret-b")


if __name__ == "__main__":
    unittest.main()
