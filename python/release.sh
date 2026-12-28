#!/bin/bash
# Prepare a clij2-fft release for PyPI: copy CI's native libraries into python/lib,
# set the version, test against the new Linux library, build, and check the result.
# It does not upload, commit or push; it prints those steps at the end.
#
# Usage:  python/release.sh <version> [--skip-tests]      e.g.  python/release.sh 0.32
#
# Needs: uv (for uvx and the throwaway test environment); a GPU with OpenCL for the tests.
# Before running: CI's native build ("[build natives]" on master) has committed lib/.
set -euo pipefail

VERSION=${1:?usage: release.sh <version> [--skip-tests]}
SKIP_TESTS=${2:-}
cd "$(dirname "$0")"                     # python/
ROOT=..
fail() { echo "release.sh: $*" >&2; exit 1; }

# 1. The native libraries CI built, from the repo root lib/
LIBS=$(python3 -c "import re; print(' '.join(re.findall(r\"'(lib/[^']+)'\", open('setup.py').read())))")
[ -n "$LIBS" ] || fail "no native libraries found in setup.py's data_files"

# clij2-fft's own libraries must be newer than the last change to the native code (0.29 and
# 0.30 shipped 2024 libraries). clFFT is a third-party library CI reuses, so it is not checked.
native_changed=$(git -C $ROOT log -1 --format=%ct -- native)
for f in $(for f in $LIBS; do case "$(basename "$f")" in *clij2fft*) echo "$f";; esac; done); do
    built=$(git -C $ROOT log -1 --format=%ct -- "$f")
    [ -n "$built" ] || fail "$ROOT/$f is not in git; run CI's native build on master first"
    [ "$built" -ge "$native_changed" ] || fail "$ROOT/$f is older than the last change to native/; run CI's native build on master first"
done

for d in $(for f in $LIBS; do dirname "$f"; done | sort -u); do
    mkdir -p "$d"
    cp --remove-destination "$ROOT/$d"/* "$d"/
done
echo "copied natives: $LIBS"

# the macOS libraries must be universal: both x86_64 and arm64
python3 - $LIBS <<'EOF'
import struct, sys
for f in (f for f in sys.argv[1:] if f.endswith('.dylib')):
    b = open(f, 'rb').read(8 + 20 * 4)
    magic, n = struct.unpack('>II', b[:8])
    cpus = {struct.unpack('>I', b[8 + 20 * i:12 + 20 * i])[0] for i in range(n)} if magic == 0xcafebabe else set()
    if cpus != {0x01000007, 0x0100000c}:
        sys.exit(f'release.sh: {f} is not a universal (x86_64 + arm64) library')
EOF

# 2. The version
sed -i "s/version='[^']*'/version='$VERSION'/" setup.py
grep -q "version='$VERSION'" setup.py || fail "could not set the version in setup.py"
echo "version: $VERSION"

# 3. Tests, against the new Linux library, in a throwaway environment
if [ "$SKIP_TESTS" != "--skip-tests" ]; then
    LD_LIBRARY_PATH=lib/linux-x86_64 PYTHONPATH=. uv run --no-project --python 3.11 \
        --with numpy --with pyopencl --with dask --with dask-image --with pytest \
        --with scikit-image --with matplotlib --with tifffile \
        python -m pytest -q tests || fail "tests failed"
fi

# 4. Build, then check the packages and that the wheel holds exactly these natives
rm -rf build "dist/clij2_fft-$VERSION"*
uvx --from build pyproject-build --outdir dist . > /dev/null
uvx twine check "dist/clij2_fft-$VERSION"*

WHEEL="dist/clij2_fft-$VERSION-py3-none-any.whl"
python3 - "$WHEEL" $LIBS <<'EOF'
import os, sys, zipfile
wheel, libs = sys.argv[1], sys.argv[2:]
with zipfile.ZipFile(wheel) as z:
    packed = {os.path.basename(n): z.read(n) for n in z.namelist() if '.data/data/' in n}
for f in libs:
    if packed.get(os.path.basename(f)) != open(f, 'rb').read():
        sys.exit(f'release.sh: the wheel does not hold {f} as copied')
print(f'{wheel}: holds the {len(libs)} native libraries as copied')
EOF

cat <<EOF

Ready. Next, by hand:
  cd python && uvx twine upload dist/clij2_fft-$VERSION*      (PyPI API token, user __token__)
  git commit -m "Release $VERSION" python/setup.py && git push
  then move scikit-ops' envs/clij2fft pin to clij2-fft==$VERSION
EOF
