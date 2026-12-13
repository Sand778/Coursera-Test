import struct
import unittest

from minero.bitcoin import (DIFF1_TARGET, block_subsidy_btc, difficulty_to_target, display_hash,
                            dsha256, hash_to_difficulty, merkle_root_from_branch, nbits_to_target,
                            network_difficulty_from_nbits, swap_words, target_to_difficulty)
from minero.trabajo import build_header_prefix, extranonce2_bytes, header_with_nonce, nonce_to_hex
from tests.pool_simulado import GENESIS_COINBASE

GENESIS_HASH = "000000000019d6689c085ae165831e934ff763ae46a2a6c172b3f1b60a8ce26f"
GENESIS_MERKLE = "4a5e1e4baab89f3a32518a88c31bc87f618f76673e2cc77ab2127b7afdeda33b"


class TestHashes(unittest.TestCase):
    def test_genesis_header(self):
        header = (struct.pack("<I", 1) + bytes(32) + bytes.fromhex(GENESIS_MERKLE)[::-1]
                  + struct.pack("<III", 1231006505, 0x1D00FFFF, 2083236893))
        self.assertEqual(display_hash(dsha256(header)), GENESIS_HASH)

    def test_genesis_coinbase_txid(self):
        self.assertEqual(display_hash(dsha256(bytes.fromhex(GENESIS_COINBASE))), GENESIS_MERKLE)

    def test_stratum_job_rebuilds_genesis(self):
        """Un trabajo Stratum armado con el génesis debe reproducir su hash exacto."""
        split = 120
        job = {
            "coinb1": GENESIS_COINBASE[:split],
            "extranonce1": GENESIS_COINBASE[split:split + 8],
            "coinb2": GENESIS_COINBASE[split + 16:],
            "merkle_branch": [],
            "version": "00000001",
            "prevhash": swap_words(bytes(32)).hex(),
            "ntime": "495fab29",
            "nbits": "1d00ffff",
        }
        en2 = bytes.fromhex(GENESIS_COINBASE[split + 8:split + 16])
        header = header_with_nonce(build_header_prefix(job, en2), 2083236893)
        self.assertEqual(len(header), 80)
        self.assertEqual(display_hash(dsha256(header)), GENESIS_HASH)

    def test_stratum_prevhash_word_order(self):
        internal = bytes(range(32))
        stratum_hex = swap_words(internal).hex()
        job = {"coinb1": "", "extranonce1": "", "coinb2": "", "merkle_branch": [],
               "version": "20000000", "prevhash": stratum_hex, "ntime": "00000000", "nbits": "1d00ffff"}
        prefix = build_header_prefix(job, b"")
        self.assertEqual(prefix[4:36], internal)
        self.assertEqual(prefix[:4], bytes.fromhex("00000020"))

    def test_merkle_branch_matches_full_tree(self):
        def next_level(level):
            if len(level) % 2:
                level = level + [level[-1]]
            return [dsha256(level[i] + level[i + 1]) for i in range(0, len(level), 2)]

        coinbase = b"coinbase"
        for count in (1, 2, 5, 8):
            txids = [dsha256(coinbase)] + [dsha256(bytes([i])) for i in range(1, count)]
            level, expected = list(txids), None
            while len(level) > 1:
                level = next_level(level)
            expected = level[0]
            # Rama Merkle de la coinbase: el "hermano" en cada nivel del árbol.
            branch, level = [], list(txids)
            while len(level) > 1:
                padded = level + [level[-1]] if len(level) % 2 else level
                branch.append(padded[1].hex())
                level = next_level(level)
            with self.subTest(transacciones=count):
                self.assertEqual(merkle_root_from_branch(coinbase, branch), expected)


class TestTargets(unittest.TestCase):
    def test_nbits(self):
        self.assertEqual(nbits_to_target(0x1D00FFFF), DIFF1_TARGET)
        self.assertEqual(nbits_to_target(0x1B0404CB), 0x0404CB * 256 ** (0x1B - 3))
        self.assertEqual(nbits_to_target(0x03123456), 0x123456)
        self.assertEqual(nbits_to_target(0x01003456), 0)
        self.assertEqual(nbits_to_target(0x04923456), 0)  # bit de signo

    def test_difficulty_roundtrip(self):
        self.assertEqual(difficulty_to_target(1), DIFF1_TARGET)
        self.assertAlmostEqual(target_to_difficulty(difficulty_to_target(0.001)), 0.001, places=9)
        self.assertAlmostEqual(target_to_difficulty(difficulty_to_target(65536)), 65536, places=6)
        self.assertAlmostEqual(network_difficulty_from_nbits("1b0404cb"), 16307.420938523983, places=6)
        with self.assertRaises(ValueError):
            difficulty_to_target(0)

    def test_hash_difficulty(self):
        digest = DIFF1_TARGET.to_bytes(32, "little")
        self.assertAlmostEqual(hash_to_difficulty(digest), 1.0)

    def test_subsidy(self):
        self.assertEqual(block_subsidy_btc(0), 50)
        self.assertEqual(block_subsidy_btc(840_000), 3.125)
        self.assertEqual(block_subsidy_btc(1_050_000), 1.5625)
        self.assertEqual(block_subsidy_btc(64 * 210_000), 0)

    def test_extranonce_and_nonce_format(self):
        self.assertEqual(extranonce2_bytes(1, 4), b"\x00\x00\x00\x01")
        self.assertEqual(extranonce2_bytes(256, 1), b"\x00")
        self.assertEqual(nonce_to_hex(0x1A2B), "00001a2b")


if __name__ == "__main__":
    unittest.main()
