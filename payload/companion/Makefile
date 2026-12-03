# Standalone companion LKM for the KernelSU selinux_hide fallback.
# Build inside the DDK environment (see docs/research/SELINUX-HIDE.md):
#   make KDIR=/opt/ddk/kdir/android17-6.18 ARCH=arm64 \
#        CROSS_COMPILE=aarch64-linux-gnu- LLVM=1 LLVM_IAS=1 CC=clang
# (the all target below invokes the kernel modules target; the local Makefile
#  has no bare `modules` target)
obj-m := o3selhide.o
KDIR ?= /opt/ddk/kdir/android17-6.18
PWD := $(shell pwd)
all:
	$(MAKE) -C $(KDIR) M=$(PWD) ARCH=arm64 CROSS_COMPILE=aarch64-linux-gnu- LLVM=1 LLVM_IAS=1 CC=clang modules
