// Decode oracle: argv[1] vocab GGUF, argv[2] file of ID lines, argv[3] unparse_special (0/1). Prints hex text per line.
#include "ggml-backend.h"
#include "llama.h"
#include <cstdio>
#include <fstream>
#include <iostream>
#include <sstream>
#include <string>
#include <vector>
int main(int argc,char**argv){
  if(argc!=4)return 2;
  llama_log_set([](ggml_log_level,const char*,void*){},nullptr);
  auto cpu=ggml_backend_dev_by_type(GGML_BACKEND_DEVICE_TYPE_CPU);ggml_backend_dev_t dev[]={cpu,nullptr};
  auto mp=llama_model_default_params();mp.devices=dev;mp.n_gpu_layers=0;mp.vocab_only=true;
  auto m=llama_model_load_from_file(argv[1],mp);if(!m){std::cerr<<"load\n";return 1;}
  auto v=llama_model_get_vocab(m);bool special=std::stoi(argv[3])!=0;
  std::ifstream in(argv[2]);std::string line;
  while(std::getline(in,line)){std::vector<int> ids;std::istringstream s(line);int x;while(s>>x)ids.push_back(x);
    std::vector<char> out(ids.size()*64+64);
    int n=llama_detokenize(v,ids.data(),int(ids.size()),out.data(),int(out.size()),false,special);
    if(n<0){out.resize(-n);n=llama_detokenize(v,ids.data(),int(ids.size()),out.data(),int(out.size()),false,special);}
    for(int i=0;i<n;i++)printf("%02x",(unsigned char)out[i]);printf("\n");}
}
