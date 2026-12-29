// Windows x64 launcher for the bundled desktop runtime.
package main

import (
	"os"
	"os/exec"
	"path/filepath"
	"syscall"
	"unsafe"
)

func show(message string) {
	ptr, _ := syscall.UTF16PtrFromString(message)
	title, _ := syscall.UTF16PtrFromString("North FPV")
	syscall.NewLazyDLL("user32.dll").NewProc("MessageBoxW").Call(0, uintptr(unsafe.Pointer(ptr)), uintptr(unsafe.Pointer(title)), 16)
}
func main() {
	exe, err := os.Executable()
	if err != nil {
		show(err.Error())
		return
	}
	dir := filepath.Dir(exe)
	for _, name := range []string{"runtime/bin/javaw.exe", "classes/studio/north/fpv/Desktop.class", "lib/lwjgl-3.3.3.jar", "assets/gl/terrain.vert"} {
		if _, err := os.Stat(filepath.Join(dir, name)); err != nil {
			show("Extract the entire North FPV ZIP first. Missing " + name)
			return
		}
	}
	command := exec.Command(filepath.Join(dir, "runtime/bin/javaw.exe"), "-Djava.awt.headless=true", "-Xmx768m", "-cp", "classes;lib/*", "studio.north.fpv.Desktop")
	command.Dir = dir
	log, err := os.CreateTemp("", "NorthFPV-*.log")
	if err == nil {
		command.Stdout = log
		command.Stderr = log
	}
	err = command.Run()
	path := ""
	if log != nil {
		path = log.Name()
		log.Close()
		if err == nil {
			os.Remove(path)
		}
	}
	if err != nil {
		show("North FPV could not run. Check OpenGL 3.3 support and your graphics driver.\n" + err.Error() + "\n" + path)
	}
}
