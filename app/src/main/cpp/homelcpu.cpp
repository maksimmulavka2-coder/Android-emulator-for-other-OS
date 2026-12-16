#include <jni.h>
#include <array>
#include <cstdint>
#include <sstream>
#include <vector>

namespace homel {
enum Op : uint8_t { NOP=0, MOVI=1, ADD=2, SUB=3, STORE=4, LOAD=5, JMP=6, JZ=7, HALT=255 };

struct CPU {
    std::array<uint32_t, 8> r{};
    std::array<uint8_t, 65536> mem{};
    uint32_t pc = 0;
    bool zero = false, halted = false;
    uint64_t steps = 0;

    uint8_t fetch8() { return mem[pc++]; }
    uint32_t fetch32() {
        uint32_t v = 0;
        for (int i=0; i<4; ++i) v |= uint32_t(fetch8()) << (i*8);
        return v;
    }
    bool step() {
        if (halted || pc >= mem.size()) return false;
        uint8_t op = fetch8();
        ++steps;
        switch (op) {
        case NOP: break;
        case MOVI: {
            uint8_t d=fetch8(); uint32_t imm=fetch32();
            if (d>=8) return false;
            r[d]=imm; zero=(r[d]==0); break;
        }
        case ADD: case SUB: {
            uint8_t d=fetch8(), a=fetch8(), b=fetch8();
            if (d>=8 || a>=8 || b>=8) return false;
            r[d]=(op==ADD) ? r[a]+r[b] : r[a]-r[b];
            zero=(r[d]==0); break;
        }
        case STORE: {
            uint8_t src=fetch8();
            uint16_t a=uint16_t(fetch8() | (fetch8()<<8));
            if (src>=8 || a+3>=mem.size()) return false;
            for(int i=0;i<4;i++) mem[a+i]=uint8_t(r[src]>>(i*8));
            break;
        }
        case LOAD: {
            uint8_t d=fetch8();
            uint16_t a=uint16_t(fetch8() | (fetch8()<<8));
            if (d>=8 || a+3>=mem.size()) return false;
            r[d]=0;
            for(int i=0;i<4;i++) r[d]|=uint32_t(mem[a+i])<<(i*8);
            zero=(r[d]==0); break;
        }
        case JMP: pc=fetch32(); break;
        case JZ: { uint32_t target=fetch32(); if(zero) pc=target; break; }
        case HALT: halted=true; break;
        default: return false;
        }
        return true;
    }
};
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_homelvm_MainActivity_nativeRunCpuTest(JNIEnv* env, jobject) {
    using namespace homel;
    CPU cpu;
    const std::vector<uint8_t> program = {
        MOVI,0,19,0,0,0, MOVI,1,23,0,0,0,
        ADD,2,0,1, STORE,2,0x00,0x01, LOAD,3,0x00,0x01, HALT
    };
    for (size_t i=0;i<program.size();++i) cpu.mem[i]=program[i];
    bool valid=true;
    while(!cpu.halted && cpu.steps<1000) {
        if(!cpu.step()) { valid=false; break; }
    }
    std::ostringstream out;
    out << "HomelCPU self-test: "
        << ((valid && cpu.halted && cpu.r[3]==42) ? "PASS" : "FAIL")
        << "\nExpected R3: 42"
        << "\nActual R3: " << cpu.r[3]
        << "\nInstructions executed: " << cpu.steps
        << "\nStatus: " << (cpu.halted ? "HALTED" : "STOPPED");
    return env->NewStringUTF(out.str().c_str());
}
