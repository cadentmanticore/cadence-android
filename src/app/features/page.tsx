import Explorer from "@/components/Explorer";
import catalog from "@/data/catalog.json";

export default function Features() {
  return <Explorer entries={catalog} />;
}
