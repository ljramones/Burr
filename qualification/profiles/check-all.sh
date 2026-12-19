#!/bin/zsh
# Every llama.cpp comparison for the profiles branch, on the current target/classes.
W=$(cd "$(dirname "$0")/../.." && pwd); F=${BURR_FAMILY_DATA:?set BURR_FAMILY_DATA to the folder with all.hex and the llama.cpp outputs}; C=${TMPDIR:-/tmp}/burr-profile-check
T=${BURR_MODELS:?set BURR_MODELS to the folder of GGUF model files}; M=${LLAMA_CPP_MODELS:?set LLAMA_CPP_MODELS to llama.cpp models folder}
CP=$W/target/classes:$C/cls; V=(${=VECTOR}); rm -rf $C/cls; javac --release 25 -cp $W/target/classes -d $C/cls $W/qualification/profiles/ProfileCheck.java || exit 1
cd $F
java $V -Xss8m -cp $CP org.dynamisengine.burrtoken.ProfileCheck llama ${BURR_LLAMA31_DEFINITION:?set BURR_LLAMA31_DEFINITION to the Llama 3.1 definition file} all.hex
for v in gpt-2:$M/ggml-vocab-gpt-2.gguf:all-gpt-2 smollm2:$F/ggml-vocab-smollm2.gguf:all-smollm2 qwen3:$T/qwen3/Qwen3-0.6B-Q8_0.gguf:real-qwen3 gpt-oss:$T/gpt-oss/gpt-oss-20b-MXFP4.gguf:real-gpt-oss llama-3.2:$T/llama-3.2/Llama-3.2-1B-Instruct-Q4_K_M.gguf:real-llama-3.2 llama-3.1:${LLAMA31_GGUF:?set LLAMA31_GGUF to the Llama 3.1 8B GGUF file}:real-llama-3.1; do
  n=${v%%:*}; r=${v##*:}; g=${${v#*:}%:*}
  java $V -Xss8m -cp $CP org.dynamisengine.burrtoken.ProfileCheck gguf $g all.hex $r-0.oracle $r-1.oracle | sed 's/ identity.*path/ path/'
  [ -f $n.attr ] && java $V -cp $CP org.dynamisengine.burrtoken.ProfileCheck attrs $g $n.attr
  d=$r-1; [ -f $d.dec0 ] || d=""; [ -n "$d" ] && java $V -cp $CP org.dynamisengine.burrtoken.ProfileCheck decode $g $r-1.oracle $d.dec0 $d.dec1
done
