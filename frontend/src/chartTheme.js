export function ringLabels() {
  return {
    label: { show: false, position: "center" },
    emphasis: {
      scaleSize: 5,
      label: {
        show: true,
        formatter: "{d}%",
        fontFamily: "Georgia",
        fontSize: 22,
        color: "#294c40",
      },
    },
  };
}
export function chartTheme() {
  return {
    animation: !window.matchMedia("(prefers-reduced-motion: reduce)").matches,
    animationDuration: 850,
    animationEasing: "cubicOut",
    color: [
      "#355b49",
      "#c19559",
      "#899e80",
      "#b46749",
      "#657a83",
      "#7c5e57",
      "#bcb096",
    ],
    textStyle: {
      fontFamily: '"Microsoft YaHei UI", sans-serif',
      color: "#616c61",
    },
  };
}
