import os
import subprocess
import sys
from pathlib import Path


def run_cmd(cmd: list[str], check: bool = True) -> subprocess.CompletedProcess:
    return subprocess.run(cmd, text=True, capture_output=True, check=check)


def main():
    task = " ".join(sys.argv[1:]).strip()
    if not task:
        task = (
            "Periksa proyek ini, analisis error build/lint jika ada, "
            "dan terapkan perbaikan minimal sesuai GEMINI.md."
        )

    if not os.environ.get("GEMINI_API_KEY"):
        print("::error::GEMINI_API_KEY tidak ditemukan di environment.", file=sys.stderr)
        sys.exit(1)

    # Baca log error opsional jika file build.log tersedia
    log_context = ""
    log_file = Path("build.log")
    if log_file.exists():
        log_text = log_file.read_text(encoding="utf-8", errors="ignore")
        # Ambil 150 baris terakhir agar hemat token & fokus ke error
        tail = "\n".join(log_text.splitlines()[-150:])
        log_context = f"\n\n### Cuplikan Log Build Terakhir:\n```\n{tail}\n```\n"

    prompt = (
        "Baca file GEMINI.md di root repositori sebagai panduan utama.\n"
        f"Tugas: {task}\n"
        "Aturan:\n"
        "- Lakukan perubahan sekecil mungkin yang tepat sasaran (minimal diff).\n"
        "- Jangan pernah menulis hardcoded secret, token, atau password keystore.\n"
        f"{log_context}"
    )

    print("Menjalankan Gemini CLI Copilot...")
    try:
        result = subprocess.run(
            ["gemini", "-p", prompt, "--approval-mode", "auto_edit"],
            text=True,
            check=False,
        )
        if result.returncode != 0:
            print(f"::warning::Gemini CLI keluar dengan kode {result.returncode}", file=sys.stderr)
            sys.exit(result.returncode)
    except FileNotFoundError:
        print(
            "::error::Perintah 'gemini' tidak ditemukan. Pastikan @google/gemini-cli sudah terpasang.",
            file=sys.stderr,
        )
        sys.exit(1)

    # Tampilkan diff singkat
    diff = run_cmd(["git", "status", "-s"], check=False)
    print("\n--- Status File Setelah Perbaikan ---")
    print(diff.stdout.strip() or "(Tidak ada perubahan file)")


if __name__ == "__main__":
    main()
